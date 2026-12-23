# BRAIN-0000: Demissão do técnico com metas e confiança da diretoria

- **Data:** 2026-12-10
- **Status:** Implementado
- **Spec relacionada:** nenhuma. O desenho está em `docs/design-demissao-e-metas.md` (seção 12 traz o estado da implementação e os desvios). Entregue no PR #88.

## Contexto

Hoje a demissão por finanças existe só como a flag `demissivel` calculada em `ConsultarPainelFinanceiroUseCase.endividamento()` (dívida maior que o limite com técnico vinculado). Ela alimenta apenas o painel. Ninguém é demitido de fato e o usuário não recebe aviso.

O projeto é um monolito Spring Boot com H2, usado para estudos. Não há Kafka, `@Scheduled` nem eventos de domínio. Não existe notificação ao usuário. `DesvincularTecnicoDoClubeUseCase` faz `clube.setTecnico(null)` e a rota é só ADMIN. `AvancarTemporadaUseCase` exige clube vinculado e lança erro sem ele.

Objetivo: demitir o técnico por mais motivos que as finanças (sequência de derrotas, metas não cumpridas), avisar o usuário e dar cara de jogo ao sistema.

## Opções consideradas

**Mecanismo de disparo e notificação**

1. **Kafka.** Consumer executa o desvínculo e outro consumer notifica. Prós: desacopla, permite reprocessar. Contras: nova infraestrutura, o projeto é um monolito e não há necessidade de escala.
2. **Eventos em memória do Spring com tabela de mensagens (escolhida).** `ApplicationEventPublisher` e `@TransactionalEventListener(AFTER_COMMIT)`. Prós: sem infraestrutura, testável com H2, o evento fica pronto para trocar por broker. Contras: sem reprocessamento nem entrega entre processos.
3. **Chamada direta no fluxo.** Prós: mais simples. Contras: acopla simulação, demissão e notificação.

**Critério de demissão**

1. **Demissão direta por regra.** Simples, mas severa (perder uma copa secundária demite).
2. **Medidor de confiança da diretoria, 0 a 100 (escolhida).** Meta cumprida sobe, falhas e finanças descem, com aviso e ultimato antes da demissão. Dá margem de recuperação e aparência de jogo.

**Cálculo das metas**

1. **Tabela fixa por faixa de força absoluta.** Quebra se a escala de força mudar e ignora os adversários.
2. **Relativa ao campeonato (escolhida).** Compara a média dos 11 melhores do clube com os participantes da edição.

## Decisão

- Usar eventos em memória do Spring. Sem Kafka agora.
- O consumidor chama diretamente o caso de uso de desvínculo, nunca a rota HTTP.
- Notificar por tabela de mensagens da diretoria, consultada pelo front.
- Demissão pelo medidor de confiança, sem demissão direta por regra isolada e sem demissão sumária. A dívida extrema tem impacto pesado no nível crítico.
- A confiança pertence ao par técnico e clube. Cada variação guarda motivo e chave de origem, que impede aplicar o mesmo impacto duas vezes.
- Regras como classes `RegraDemissao` que devolvem impactos de confiança: dívida, sequência de derrotas, goleada sofrida, meta de campeonato, meta geral.
- Força do clube é a média dos 11 melhores jogadores. Com menos de 11, preenche com zero.
- Meta relativa ao campeonato, gerada por edição, com snapshot gravado na criação e nunca recalculado.
- Uma meta por campeonato disputado e uma meta geral por temporada (melhorar elenco ou melhorar arrecadação).
- Metas só para clubes com técnico vinculado. Ao trocar de clube, as metas do clube antigo são canceladas e novas são geradas. Temporadas iniciadas antes da funcionalidade ficam sem metas, sem migração.
- O usuário vê as metas ao iniciar a temporada, por mensagem da diretoria.
- Aviso e ultimato enviados uma vez por faixa, e carência de N jogos após assumir um clube.
- Pós-demissão: o usuário escolhe um clube livre dentre os que têm derrotas seguidas ou problemas financeiros. O clube que o demitiu fica indisponível na temporada. Se a lista ficar vazia, relaxa os critérios e lista todos os clubes livres exceto o vetado.
- Pontos de publicação de eventos: `SimularRodadaUseCase` (partida finalizada, rodada concluída, edição encerrada, eliminação), `IniciarTemporadaUseCase`, `FinalizarTemporadaUseCase` e `VincularTecnicoAoClubeUseCase`.

## Motivos

- O projeto é de estudos e monolítico. Kafka acrescenta infraestrutura sem ganho real agora.
- Eventos em memória com o contrato bem definido permitem trocar para Kafka depois sem reescrever as regras.
- O medidor evita demissões injustas por um evento isolado e dá o aspecto de jogo desejado.
- Meta relativa se mantém válida se a escala de força mudar, e reflete contra quem o clube joga.
- Congelar o snapshot impede baixar a meta vendendo jogadores.
- Sem metas, a demissão por derrota ou por perder campeonato pareceria arbitrária.

## Riscos levantados (advogado do diabo)

- **Duplicidade:** reprocessar um evento pode aplicar impacto duas vezes. Mitigação: chave de origem única por técnico e clube.
- **Idempotência da demissão:** `desvincular` hoje lança exceção quando não há técnico. O fluxo automático precisa de um método silencioso para não gerar erro nem segunda mensagem.
- **Evento sem dados:** depois do desvínculo `clube.getTecnico()` é `null`. O evento deve carregar `tecnicoId`, `clubeId`, dívida, limite e motivo.
- **Falha em regra desfazendo partida:** avaliações rodam na transação da simulação. Isolar erro por regra e registrar, sem reverter a partida.
- **Usuário travado sem clube:** `AvancarTemporadaUseCase` lança erro sem clube. É preciso fluxo de escolha e resposta clara no avanço.
- **Participantes indefinidos:** copas com entrada em fases posteriores, edições adicionadas depois e participantes por classificação. A meta é gerada quando o clube entra na edição.
- **Mensagens repetidas:** aviso e ultimato por faixa, não por partida.
- **Técnico recém-contratado em clube em crise:** carência de N jogos com piso de confiança.
- **Dados ausentes:** não existem peso de campeonato, meta nem data de vínculo. Peso pode vir de `AbrangenciaCampeonato`. A data de vínculo precisa ser criada.
- **Rebaixamento:** não foi verificado se o jogo tem esse conceito. Se não tiver, "evitar a parte de baixo" usa posição absoluta.
- **Escopo grande:** não fazer tudo num único PR.

## Próximos passos

Entrega em quatro etapas:

1. Tabela de mensagens, `TecnicoDemitidoEvent`, avaliador, `RegraDemissao` e regra de dívida.
2. Entidade de confiança e histórico, avisos, ultimato, carência, regras de sequência de derrotas e goleada.
3. Metas por campeonato com snapshot, avaliação no encerramento e na eliminação, mensagem de metas no início da temporada e regeneração na troca de clube.
4. Meta geral, lista de clubes elegíveis após a demissão, veto e rotas de leitura.

Novas rotas devem entrar em `docs/api-contract.md`, `.kiro/steering/api-contract.md`, `openapi.json`, na collection do Postman e em `AutorizacaoPerfisIntegrationTest`.

Não foi criada uma spec separada: `docs/design-demissao-e-metas.md` cumpriu esse papel e referencia as decisões deste brainstorm.
