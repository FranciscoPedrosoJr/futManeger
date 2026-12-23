# Desenho: demissão do técnico, metas e confiança da diretoria

Status: implementado nas quatro etapas do plano (seção 10) na branch `87-demissao`. A seção 12 registra o que foi feito e onde a implementação se afasta deste desenho.

## 1. Objetivo

Hoje a demissão por finanças existe só como a flag `demissivel` calculada em
`ConsultarPainelFinanceiroUseCase.endividamento()`. Ninguém é demitido de fato e o
usuário não recebe aviso.

Este desenho introduz:

- metas por campeonato e uma meta geral por temporada, geradas para clubes que têm usuário;
- um medidor de confiança da diretoria (0 a 100) que sobe e desce conforme resultados, metas e finanças;
- demissão automática quando a confiança chega a zero, com avisos antes (ultimato);
- uma caixa de mensagens da diretoria para comunicar metas, avisos e demissão;
- um fluxo pós-demissão em que o usuário escolhe um novo clube dentre opções limitadas.

## 2. Decisões fechadas

| Tema | Decisão |
|---|---|
| Mecanismo de eventos | Eventos em memória do Spring (`ApplicationEventPublisher`). Sem Kafka. A troca por um broker fica possível depois, porque os eventos já estarão definidos. |
| Notificação | Tabela de mensagens da diretoria, consultada pelo front. |
| Força do clube | Média dos 11 melhores jogadores por força. Com menos de 11 jogadores, soma o que existe e preenche com zero. |
| Meta | Relativa ao campeonato: depende da posição de força do clube entre os participantes da edição. |
| Quantidade | Uma meta por campeonato disputado e uma meta geral por temporada (elenco ou arrecadação). |
| Demissão | Pelo medidor de confiança. Nenhuma regra isolada demite diretamente. |
| Quem recebe metas | Somente clubes com técnico vinculado (usuário). |
| Troca de clube no meio da temporada | Gera novas metas para o novo clube. |
| Visibilidade | O usuário vê as metas ao iniciar a temporada, por mensagem da diretoria. |
| Dados antigos | Temporadas iniciadas antes da funcionalidade não recebem metas. Sem migração de dados. |

## 3. Eventos de domínio

Publicados dentro da transação do fluxo atual e consumidos com
`@TransactionalEventListener(AFTER_COMMIT)` quando o efeito for gravar mensagem.
Avaliações que alteram estado (confiança, demissão) rodam na mesma transação do fato que as originou.

| Evento | Publicado em | Usado por |
|---|---|---|
| `PartidaFinalizadaEvent` | `SimularRodadaUseCase`, após `atualizarTabela` (partida normal e configurável) | sequência de derrotas, goleada sofrida |
| `RodadaConcluidaEvent` | `concluirRodadaNormal` e `concluirRodadaConfiguravel`, depois de `cobrarSalariosSeMes` | dívida, posição na tabela |
| `EdicaoEncerradaEvent` | `encerrarEdicao` |
| ParticipanteEliminadoEvent | GerarMataMataConfiguravelUseCase.gerarProximaFase (perdedores da fase concluída) e GerarRodadasMataMataUseCase (quem não passa da fase de grupos e os perdedores de cada fase do mata-mata legado) | meta do campeonato (título, posição, fase) |
| `ParticipanteEliminadoEvent` | fim de fase de mata-mata (`ConfrontoMataMataService`, `concluirRodadaConfiguravel`) | meta de fase mínima |
| `TemporadaIniciadaEvent` | `IniciarTemporadaUseCase` | geração de metas |
| `TemporadaFinalizadaEvent` | `FinalizarTemporadaUseCase` | meta geral |
| `TecnicoVinculadoEvent` | `VincularTecnicoAoClubeUseCase` | geração de metas, confiança inicial |
| `TecnicoDemitidoEvent` | serviço de confiança | gravar mensagem, registrar veto do clube |

Cada evento carrega os identificadores e valores necessários (clube, técnico, edição, dívida, limite etc.).
Depois do desvínculo, `clube.getTecnico()` é `null`, portanto o listener não pode consultá-lo.

## 4. Metas

### 4.1 Cálculo da força

Força do clube = média da `forca` dos 11 jogadores mais fortes do elenco.

### 4.2 Meta por campeonato

Para cada edição que o clube do usuário disputa, calcula-se a força de todos os participantes,
ordena-se e obtém-se a posição relativa do clube (percentil). A faixa define a meta:

| Posição de força | Pontos corridos | Mata-mata |
|---|---|---|
| Top 10% | Título | Título |
| Até 30% | Top 4 | Semifinal |
| Até 60% | Meio da tabela | Quartas de final |
| Restante | Evitar a parte de baixo | Passar a primeira fase |

As faixas e os alvos ficam em properties (seção 8).

Regras de geração:

- A meta nasce quando os participantes da edição estão definidos e o clube está entre eles. Isso cobre copas com entrada em fases posteriores (`AtribuirFasesDeEntradaService`), edições adicionadas depois (`AdicionarCampeonatoNaTemporadaUseCase`) e participantes por classificação.
- Em copas, a fase mínima considera a fase em que o clube entra.
- O snapshot (força média, posição, tamanho do campo) é gravado na criação e nunca recalculado. Isso impede baixar a meta vendendo jogadores.
- O peso da meta pode derivar de `AbrangenciaCampeonato`, sem coluna nova em `CampeonatoEntity`.

### 4.3 Meta geral da temporada

Uma por clube e temporada, escolhida de forma determinística pelo estado do clube:

- **Melhorar elenco:** média dos 11 melhores deve subir X pontos em relação ao snapshot do início. Indicada para elenco abaixo da mediana.
- **Melhorar arrecadação:** a soma das transações positivas da temporada (`temporadaId` já existe em `TransacaoFinanceiraEntity`) deve superar a da temporada anterior. Na primeira temporada, supera um valor-base calculado a partir do elenco. Indicada para elenco acima da mediana.

A avaliação ocorre em `TemporadaFinalizadaEvent`.

### 4.4 Status e cancelamento

Status: `EM_ANDAMENTO`, `CUMPRIDA`, `FALHOU`, `CANCELADA`. Metas do clube antigo viram `CANCELADA`
quando o técnico troca de clube. Elas não geram impacto na confiança.

### 4.5 Quando uma meta falha

- Mata-mata: na eliminação anterior à fase mínima.
- Título: quando outro clube é campeão.
- Pontos corridos: no fim da edição. A detecção antecipada por impossibilidade matemática fica fora da primeira versão.

## 5. Confiança da diretoria

### 5.1 Modelo

A confiança pertence ao par técnico e clube. Ao trocar de clube, começa com o valor inicial. Cada variação gera um registro com:

- valor do impacto e confiança resultante;
- motivo e descrição legível;
- **chave de origem** (exemplos: `PARTIDA:123`, `META:45`, `DIVIDA:rodada-12`), única por par técnico/clube, para impedir que reprocessar um evento aplique o impacto duas vezes;
- data.

O registro alimenta a tela "por que minha confiança mudou" e os testes.

### 5.2 Regras (`RegraDemissao`)

Cada regra recebe um contexto e devolve zero ou mais impactos (positivos ou negativos):

```
List<ImpactoConfianca> avaliar(ClubeEntity clube, ContextoAvaliacao ctx)
```

Regras da primeira versão:

| Regra | Evento | Efeito |
|---|---|---|
| Dívida excessiva | `RodadaConcluidaEvent` | impacto negativo crescente conforme o risco (`ALTO`, `CRITICO`) |
| Sequência de derrotas | `PartidaFinalizadaEvent` | impacto negativo ao atingir N derrotas seguidas |
| Goleada sofrida | `PartidaFinalizadaEvent` | impacto negativo quando a diferença supera o limite |
| Meta de campeonato | `EdicaoEncerradaEvent`, `ParticipanteEliminadoEvent` | positivo se cumprida, negativo se falhou, ambos ponderados pelo peso |
| Meta geral | `TemporadaFinalizadaEvent` | positivo ou negativo |

A sequência de derrotas é calculada a partir das partidas finalizadas, sem coluna nova.

### 5.3 Faixas e demissão

- Aviso: confiança abaixo do limite de aviso gera mensagem `AVISO` (uma vez por faixa).
- Ultimato: abaixo do limite de ultimato gera mensagem `ULTIMATO` (uma vez por faixa).
- Demissão: confiança chegou a zero.

Carência: nos primeiros N jogos após o vínculo, impactos negativos são registrados, mas a confiança não cai
abaixo de um piso acima de zero. Isso evita demitir quem acabou de assumir um clube em crise.

Não existe demissão sumária. A dívida extrema deve ter impacto negativo suficientemente pesado no nível crítico.

### 5.4 Demissão

1. Revalida dentro da transação que a confiança continua em zero e que o clube ainda tem aquele técnico.
2. Chama `DesvincularTecnicoDoClubeUseCase`. Esse caso de uso é reaproveitado, nunca a rota HTTP.
3. Publica `TecnicoDemitidoEvent`.
4. O listener grava a mensagem de demissão e registra o veto.

O desvínculo automático precisa ser idempotente: se o técnico já saiu, não lança erro nem gera segunda mensagem.
Hoje `desvincular` lança `DadosInvalidosException` nesse caso, então o fluxo automático usa um método próprio
ou uma checagem prévia.

## 6. Fluxo pós-demissão

O técnico demitido fica sem clube. Hoje `AvancarTemporadaUseCase` lança erro para usuário sem clube vinculado,
então é preciso um fluxo de escolha de novo clube.

- Lista de opções: clubes sem técnico que estejam em situação ruim, para dar realismo. Critérios de elegibilidade:
  - com derrotas seguidas acima de um limite, ou
  - com problemas financeiros (risco `ALTO` ou `CRITICO` no endividamento).
- Veto: o clube que demitiu o técnico não aparece na lista durante a temporada em que ocorreu a demissão.
- A escolha usa o fluxo de vínculo existente. `VincularTecnicoAoClubeUseCase` continua responsável por vincular e dispara `TecnicoVinculadoEvent`, que gera metas e confiança inicial.
- Enquanto o técnico não escolhe, o avanço da temporada responde com mensagem clara em vez de erro genérico.

Lista vazia: resolvido. Sem clube que atenda aos critérios, a lista traz todos os clubes livres exceto o vetado (`motivo = LIVRE`).

## 7. Mensagens da diretoria

Tabela `mensagem_diretoria`, por usuário (técnico):

- tipo: `METAS_TEMPORADA`, `AVISO`, `ULTIMATO`, `DEMISSAO`, `META_CUMPRIDA`, `META_FALHOU`;
- título, texto, clube, temporada, dados do contexto (dívida, limite, confiança), data, lida ou não lida.

Textos no tom da diretoria. Exemplo de demissão: "Diretoria do {clube}: diante da dívida de R$ X, acima do limite de R$ Y, decidimos encerrar seu vínculo."

Aviso e ultimato são enviados uma vez por faixa, não a cada partida.

## 8. Configuração

`@ConfigurationProperties` no padrão de `FinanceiroProperties`:

- confiança inicial, limites de aviso e ultimato, piso durante a carência e duração da carência em jogos;
- impacto por regra e por nível de risco;
- N de derrotas seguidas e diferença de gols para goleada;
- faixas de percentil e alvos por tipo de campeonato;
- X de evolução da meta de elenco e valor-base da meta de arrecadação.

## 9. API (leitura)

Para o perfil `TECNICO`:

- `GET /diretoria/metas` (metas do clube atual, na temporada em andamento);
- `GET /diretoria/confianca` (valor atual e histórico);
- `GET /diretoria/mensagens` e marcação como lida;
- `GET /diretoria/clubes-disponiveis` (opções pós-demissão).

Os caminhos finais devem seguir a convenção da `api-contract.md`. Cada rota nova deve ser registrada em:

- `docs/api-contract.md` e `.kiro/steering/api-contract.md`;
- `openapi.json`;
- a collection do Postman;
- `AutorizacaoPerfisIntegrationTest`.

## 10. Plano de entrega

1. **Base:** tabela de mensagens, `TecnicoDemitidoEvent`, avaliador e `RegraDemissao`, regra de dívida. Ainda sem medidor, demissão direta só para validar o fluxo e substituída na etapa seguinte.
2. **Confiança:** entidade e histórico de impactos, chave de origem, carência, avisos e ultimatos, regra de sequência de derrotas e goleada.
3. **Metas:** geração com snapshot, avaliação ao encerrar edição e eliminação, mensagem de metas no início da temporada, regeneração na troca de clube.
4. **Meta geral e pós-demissão:** metas de elenco e arrecadação, lista de clubes elegíveis, veto, rotas de leitura.

Cada etapa é testável com H2 e valores de configuração simples.

## 11. Riscos e pontos de atenção

- **Duplicidade:** `ProcessadorEventoCalendarioService` já protege contra processar um evento duas vezes. As regras de confiança dependem da chave de origem para não depender disso.
- **Transações:** avaliações rodam na transação da simulação. Falha numa regra não deve desfazer a partida. Isolar com tratamento de exceção por regra, registrando o erro.
- **Participantes indefinidos:** metas de edições com participantes ainda não definidos são geradas depois, no evento correspondente.
- **Rebaixamento:** o jogo não tem esse conceito. A meta "evitar a parte de baixo" usa a posição absoluta na tabela (fora do último quarto).
- **Texto:** vários arquivos do projeto mostram problemas de codificação em mensagens com acentos quando lidos no terminal. Conferir a codificação ao criar novas mensagens.

## 12. Estado da implementação

### 12.1 O que foi entregue

| Etapa | Entrega |
|---|---|
| 1. Base | `RodadaConcluidaEvent`, `TecnicoDemitidoEvent`, tabela `mensagem_diretoria`, `RegraDemissao`, `AvaliadorDemissaoService`, `EndividamentoService` (cálculo extraído do painel financeiro) e `DesvincularTecnicoDoClubeUseCase.desvincularSeVinculado` (idempotente). |
| 2. Confiança | Tabelas `confianca_tecnico` e `historico_confianca` (chave de origem única por técnico e clube), carência, avisos e ultimatos por faixa, regras de dívida, sequência de derrotas e goleada sofrida. A demissão só ocorre com confiança zero. |
| 3. Metas | Tabela `meta_campeonato` com snapshot de força, geração ao iniciar a temporada e ao trocar de clube, avaliação ao encerrar a edição, mensagens de metas e de resultado. |
| 4. Meta geral e pós-demissão | Tabelas `meta_geral_temporada` e `demissao_tecnico`, avaliação ao finalizar a temporada, lista de clubes elegíveis com veto, escolha de novo clube e rotas `/diretoria/**`. |

Pacotes: eventos em `application/evento`, regras e serviços em `application/usecase/diretoria`, entidades em `infrastructure/persistence/entity`, configuração em `DiretoriaProperties` (prefixo `futmaneger.diretoria`).

### 12.2 Eventos efetivamente implementados

| Evento | Publicado em |
|---|---|
| `PartidaFinalizadaEvent` | `SimularRodadaUseCase`, partida normal e configurável |
| `RodadaConcluidaEvent` | `concluirRodadaNormal` e `concluirRodadaConfiguravel`, depois de `cobrarSalariosSeMes` |
| `EdicaoEncerradaEvent` | `encerrarEdicao` |
| ParticipanteEliminadoEvent | GerarMataMataConfiguravelUseCase.gerarProximaFase (perdedores da fase concluída) e GerarRodadasMataMataUseCase (quem não passa da fase de grupos e os perdedores de cada fase do mata-mata legado) |
| `TemporadaIniciadaEvent` | `IniciarTemporadaUseCase` |
| `TemporadaFinalizadaEvent` | `FinalizarTemporadaUseCase` |
| `TecnicoVinculadoEvent` | `VincularTecnicoAoClubeUseCase` |
| `TecnicoDemitidoEvent` | `AvaliadorDemissaoService` |
| `ConfiancaFaixaEvent`, `MetasGeradasEvent`, `MetaAvaliadaEvent`, `MetaGeralAvaliadaEvent` | internos, só para gravar mensagens depois do commit |

### 12.3 Desvios deste desenho

- **Rota `POST /diretoria/clube` (não prevista).** `/vinculo/**` é exclusivo de `ADMIN`, então o técnico demitido não conseguiria assumir outro clube. A rota exige demissão pendente e aceita só um clube da lista oferecida. Ela reaproveita `VincularTecnicoAoClubeUseCase`.
- **Veto e pendência na mesma tabela.** `demissao_tecnico` guarda o veto (clube que demitiu, na temporada da demissão) e a pendência de escolher novo clube. Qualquer novo vínculo resolve a pendência.
- **Dívida avaliada só nas rodadas de cobrança de salário** (a cada `rodadasPorCiclo` rodadas), com chave `DIVIDA:T{temporada}:R{rodada}`, e não em toda rodada.
- **Sequência de derrotas:** cada derrota que mantém ou amplia uma sequência de pelo menos N derrotas gera impacto.
- **Carência:** o contador de jogos é incrementado a cada `PartidaFinalizadaEvent` e não tem chave de origem. Reprocessar o mesmo evento contaria o jogo duas vezes.
- **Zona baixa e meio da tabela:** como não há rebaixamento, "evitar a parte de baixo" é terminar fora do último quarto da tabela e "meio da tabela" é terminar na metade de cima. Os dois valores estão em `DiretoriaProperties`.
- **Meta de campeonato em copas com fases configuradas:** quando a meta nasce garantida pela fase de entrada, ela é trocada por "passar da primeira fase" (ou título, se o clube entra na final).
- **Edições adicionadas depois do início:** não geram metas, porque o sistema só permite adicionar campeonatos com a temporada aguardando início.
- **Metas canceladas e retorno ao mesmo clube:** metas `CANCELADA` não são reativadas se o técnico voltar ao mesmo clube na mesma temporada.
- **Eliminação antecipada (seções 3 e 4.5).** Ao ser eliminado, o clube tem as metas abertas do mata-mata fechadas na hora. O resultado final dele já está definido, então a meta sai `CUMPRIDA` ou `FALHOU` conforme a fase alcançada. Não há segunda avaliação no fim da edição. No mata-mata legado (grupos e depois fases fixas), a eliminação na fase de grupos é publicada quando o primeiro mata-mata é gerado.
- **Isolamento de falhas (seção 11).** `AvaliadorDemissaoService` trata o erro de cada regra e também de cada clube avaliado (registro de jogo, aplicação na confiança e demissão). O erro é registrado em log e a simulação segue. `ConfiancaService.registrarJogo` e `aplicar` não abrem transação própria, para que uma falha de lógica nelas não marque a transação da simulação para rollback. Um erro de persistência (banco) continua desfazendo a transação.
- **Alvos por faixa em properties (seção 8).** `futmaneger.diretoria.alvos-pontos-corridos` e `futmaneger.diretoria.alvos-mata-mata` recebem 4 alvos, da faixa mais forte para a mais fraca. A configuração é validada na carga: exige 4 itens e recusa alvos de outro formato de campeonato.
- **`.kiro/steering/api-contract.md`.** O arquivo não existe neste repositório. O `docs/api-contract.md` é o contrato que o desenho pede para copiar ao steering do front, então a cópia fica a cargo do repositório do front.
- **Vínculos anteriores à funcionalidade:** não têm registro de confiança até o primeiro impacto. `GET /diretoria/confianca` devolve o valor inicial, sem histórico.

### 12.4 Valores padrão (`futmaneger.diretoria.*`)

Estes valores não passaram por teste de balanceamento. Ajuste-os pelas properties.

| Grupo | Padrão |
|---|---|
| Confiança | inicial 60, aviso abaixo de 40, ultimato abaixo de 20, piso da carência 15, carência de 5 jogos |
| Regras | dívida `ALTO` -2 e `CRITICO` -10; 4 derrotas seguidas, impacto -5; goleada com 4 gols de diferença, impacto -3 |
| Metas de campeonato | faixas de percentil 10%, 30% e 60%; alvos por faixa configuráveis (pontos corridos: título, top 4, meio da tabela, evitar zona baixa; mata-mata: título, semifinal, quartas, primeira fase); top 4; impacto ±3 vezes o peso da abrangência (1 a 4) |
| Meta geral | elenco +2 de força média; arrecadação-base 10% do valor do elenco; impacto ±5 |
| Pós-demissão | até 5 clubes oferecidos |

Os contratos das rotas estão em `docs/api-contract.md`, seção 12.