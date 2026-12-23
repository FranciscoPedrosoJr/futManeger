---
inclusion: always
---

# FutManeger — Contrato da API (Backend)

> Este documento descreve o backend (Spring Boot) do FutManeger para orientar o
> desenvolvimento do front-end. Leve este arquivo para `.kiro/steering/` do
> repositório do front para que o assistente conheça o que já está implementado.
>
> **Base URL (dev):** `http://localhost:10300`
> **Autenticação:** JWT via header `Authorization: Bearer <token>`.
> Todas as rotas exigem token, exceto `/api/auth/**` e as de documentação
> (`/swagger`, `/swagger-ui/**`, `/v3/api-docs/**`, `/api-docs/**`).
> **Perfis:** `ADMIN` configura e administra o jogo. `TECNICO` executa operações de
> jogo somente no clube vinculado à própria conta; consultas gerais continuam disponíveis.
> O H2 Console exige `ADMIN` e não é público.
> **Erros de segurança:** token ausente, inválido ou expirado retorna 401. Um usuário
> autenticado sem o perfil necessário recebe 403.
> **Sessão:** stateless (não há cookie de sessão; o token é a única credencial).
> **CORS:** liberado para `http://localhost:*` e `http://127.0.0.1:*` com os métodos
> `GET, POST, PUT, PATCH, DELETE, OPTIONS` (configurável em
> `futmaneger.cors.allowed-origin-patterns`).

---

## Novidades desta versão (o que o front precisa ajustar)

**Segurança e autorização**
- `POST /api/auth/registrar` sempre cria uma conta `TECNICO`. O cliente não pode escolher o perfil.
- `POST /api/auth/login` agora retorna `perfil: "ADMIN" | "TECNICO"`.
- Operações de cadastro, edição, exclusão, configuração de competições, simulação global,
  vínculos e consultas arbitrárias de financeiro exigem `ADMIN`.
- Escalação, compra, venda, calendário e financeiro do próprio clube derivam o técnico do JWT.
  O backend não confia em um `clubeId` enviado pelo cliente.

**Quebras de contrato**
- `POST /escalacao` não recebe mais `clubeId`.
- `POST /transferencias/comprar` não recebe mais `clubeId`.
- `GET /buscar/tecnicos` e `GET /buscar/clubes` agora retornam DTOs seguros.
- Nenhuma resposta de técnico contém senha ou hash.

**Rotas novas**
- Clube autenticado: `GET /vinculo/meu-clube` e `GET /financeiro/meu-clube/extrato`.
- Diretoria (exclusivo `TECNICO`): `GET /diretoria/metas`, `GET /diretoria/confianca`, `GET /diretoria/mensagens`,
  `PATCH /diretoria/mensagens/{id}/lida`, `GET /diretoria/clubes-disponiveis` e `POST /diretoria/clube`. Ver seção 12.
- Painel financeiro: `GET /financeiro/meu-clube` e `GET /financeiro/clubes/{clubeId}/painel`.
  Novas categorias de transação: `COTA_TV` e `PATROCINIO`. Extrato ainda não expõe `dataJogo`/`temporadaId`; o painel sim.
- Calendário e avanço da temporada: `PATCH /temporadas/{id}/iniciar`,
  `GET /temporadas/{id}/calendario`, `GET /temporadas/{id}/calendario/proximo`,
  `POST /temporadas/{id}/avancar` e `POST /temporadas/{id}/calendario/eventos/{eventoId}/simular`.
- Período do campeonato: `PATCH /editar/campeonato/{id}/periodo`.

- `POST /temporadas/{id}/avancar`: `situacao` ganhou o valor `DEMITIDO`. Trate-o (ou o valor desconhecido) na tela do avanço.
**Campos novos (não quebram o que já existe)**
- `TemporadaResponseDTO`: `dataAtual`, `calendarioGerado` e, em cada item de `campeonatos`,
  `dataInicioPrevista` e `dataFimPrevista`.
- `POST /cadastrar/campeonatos`: `mesInicio`, `mesFim` e `tipo` são opcionais.
  Informe `tipo` como `PONTOS_CORRIDOS` ou `MATA_MATA` para não depender da inferência legada.
- `GET /buscar/campeonatos`: `mesInicio` e `mesFim`.

**Mudanças de comportamento**
- Abrangências `COPA_NACIONAL`, `COPA_INTERNACIONAL` e `COPA_DO_MUNDO` agora são sempre
  `MATA_MATA`; tentar cadastrá-las explicitamente como `PONTOS_CORRIDOS` retorna 400.
  Copas com quantidade não compatível com o formato antigo (por exemplo, 40 clubes) recebem
  automaticamente fase preliminar e entradas diretas nas fases seguintes.
- Ao iniciar uma temporada, os mata-matas têm prioridade e o backend reserva datas para as
  fases ainda não geradas antes de distribuir as ligas. Assim, uma fase futura não trava o `avancar`.
- Copas legadas cadastradas como pontos corridos são corrigidas automaticamente na inicialização
  somente quando todas as edições ainda aguardam início e não possuem resultados/calendário oficial.
- Não é mais possível adicionar campeonato a uma temporada que já foi iniciada ou finalizada
  (retorna 400).
- Finalizar uma temporada que já está finalizada retorna 400. Havendo calendário, finalizar
  também retorna 400 enquanto existirem partidas ou acontecimentos pendentes.
- Os clubes pré-classificados só vêm da temporada imediatamente anterior (ano - 1).
- Para usar `avancar` o técnico logado **precisa estar vinculado a um clube**.
- `PATCH` passou a ser aceito pelo CORS (antes o navegador bloqueava `PATCH /editar/clube-saldo`).

---

## Visão geral de domínios

O sistema é um gerenciador de futebol. Os domínios principais:

1. **Autenticação / Técnico** — cadastro e login do usuário (o "técnico").
2. **Clubes** — times, com saldo financeiro e preço de ingresso.
3. **Jogadores** — elenco, com força e valor de mercado.
4. **Vínculos** — técnico ↔ clube, jogador ↔ clube.
5. **Países** — tabela de lookup país → continente (para campeonatos continentais).
6. **Campeonatos** — o "molde" da competição (abrangência, formato, premiação).
7. **Regras avançadas de campeonato** — cotas estaduais, vínculos de classificação
   (acesso/rebaixamento), fases configuráveis de mata-mata.
8. **Temporadas e Edições** — a disputa concreta de um campeonato numa temporada.
   Inclui o **calendário global** e o **avanço automático** da temporada.
9. **Rodadas e Simulação** — geração e simulação de partidas.
10. **Financeiro** — extrato, transferências, bilheteria, salários, premiação.

Conceito-chave: **Campeonato** é o molde reutilizável; **Edição** é esse campeonato
sendo disputado numa **Temporada** específica. Participantes, rodadas, tabela e
campeão pertencem à edição, não ao campeonato.

---

## Fluxo do usuário (front)

O fluxo separa a configuração administrativa das operações do técnico:

1. **Criar conta e entrar:**
   - Criar conta → `POST /api/auth/registrar`. A conta nasce como `TECNICO`.
   - Logar → `POST /api/auth/login`. Guarde o `token` e o `perfil` retornados.
   - Envie `Authorization: Bearer <token>` nas chamadas protegidas.
2. **Montar a base do jogo (`ADMIN`):**
   - Cadastrar países → `POST /paises`.
   - Cadastrar clubes → `POST /cadastrar/clubes`.
   - Cadastrar jogadores → `POST /cadastrar/jogadores`.
   - Vincular um técnico a um clube → `POST /vinculo/tecnico-clube`.
3. **Criar competições (`ADMIN`):**
   - Cadastrar campeonato → `POST /cadastrar/campeonatos`.
   - Configurar cotas estaduais, vínculos de classificação e fases de mata-mata.
4. **Montar a temporada (`ADMIN`):**
   - Criar temporada e adicionar campeonatos.
   - Gerar rodadas → `POST /cadastrar/edicoes/{id}/rodadas`.
   - Iniciar temporada → `PATCH /temporadas/{id}/iniciar`.
5. **Disputar (`TECNICO` ou `ADMIN` vinculado a clube):**
   - Consultar o próprio vínculo → `GET /vinculo/meu-clube`.
   - Escalar jogadores do próprio clube → `POST /escalacao`.
   - Avançar → `POST /temporadas/{id}/avancar`.
   - Disputar a próxima partida → `POST /temporadas/{id}/calendario/eventos/{eventoId}/simular`.
   - Comprar e vender jogadores e consultar o financeiro pelas rotas do próprio clube.
6. **Encerrar (`ADMIN`):**
   - Finalizar temporada → `PATCH /temporadas/{id}/finalizar`.
   - Consultar campeões e resultados.

O front deve esconder ou desabilitar ações administrativas quando `perfil` for `TECNICO`.
O backend sempre valida o perfil; esconder a ação no front não substitui essa validação.

---

## 1. Autenticação

- `POST /api/auth/registrar` — cria o técnico com perfil `TECNICO`.
  - Request: `{ "nome": string, "email": string, "senha": string }`
  - O backend ignora qualquer tentativa de enviar `perfil` no cadastro.
  - Response: `{ "id": number, "nome": string, "email": string }` (não retorna senha)
- `POST /api/auth/login` — autentica e devolve o JWT.
  - Request: `{ "email": string, "senha": string }`
  - Response: `{ "id": number, "nome": string, "email": string, "token": string, "perfil": "ADMIN" | "TECNICO" }`
  - O front deve armazenar `token`, usar `perfil` para montar a interface e enviar o token
    como `Authorization: Bearer <token>`.
  - O JWT contém o ID e a versão de autenticação. O backend consulta a conta e o perfil
    atuais em cada requisição. Excluir a conta ou trocar senha/perfil invalida tokens anteriores.
  - Tokens ausentes, inválidos, revogados ou expirados retornam 401.

O backend exige `FUTMANEGER_SECURITY_JWT_SECRET` em Base64 com pelo menos 32 bytes.
`FUTMANEGER_SECURITY_JWT_EXPIRATION` é opcional e usa duração ISO-8601 (`PT24H` por padrão).
Para promover uma conta existente, defina `FUTMANEGER_SECURITY_ADMIN_EMAIL`. Em uma base
vazia, defina também `FUTMANEGER_SECURITY_ADMIN_NAME` e
`FUTMANEGER_SECURITY_ADMIN_PASSWORD` com pelo menos 12 caracteres. Por padrão, a aplicação
não inicia sem um administrador; `FUTMANEGER_SECURITY_REQUIRE_ADMIN=false` só deve ser usado
em testes ou ambientes isolados.

---

## 2. Clubes

- `POST /cadastrar/clubes` — cadastra um clube (**ADMIN**).
  - Request: `{ "nome": string, "pais": string, "estado": string, "ehSelecao": boolean, "precoIngresso": number }`
  - `ehSelecao`: marca o clube como seleção nacional (usado em campeonatos de seleções).
  - `precoIngresso`: preço unitário do ingresso (base do cálculo de bilheteria).
  - Response: `{ "id": number, "nome": string, "estado": string, "pais": string }`
- `PUT /editar/clube/{id}` — edita dados do clube (**ADMIN**).
  - Request: `{ "nome": string, "estado": string, "pais": string, "saldo": number, "tecnicoId": number }`
- `PATCH /editar/clube-saldo` — ajuste manual de saldo (**ADMIN**; incremental; valor negativo debita).
  - Request: `{ "clubeId": number, "valor": number }`
  - Valida: não permite deixar o saldo negativo. Registra transação de categoria `AJUSTE`.
- `GET /buscar/clubes` — lista DTOs seguros de clubes.
  - Response: `{ id, nome, estado, pais, ehSelecao, saldo, precoIngresso, tecnico, tecnicoId }[]`.
  - `tecnico`, quando existe, contém somente `{ id, nome, email, perfil }`.
- `DELETE /excluir/clubes/{id}` — exclui um clube (**ADMIN**).

---

## 3. Jogadores

- `POST /cadastrar/jogadores` — cadastra jogadores em lote (**ADMIN**).
  - Request: `{ "jogadores": [ { "nome": string, "posicao": string, "forca": number, "diferenciado": boolean, "identificacaoComClube": boolean, "clubeId": number } ] }`
  - `posicao` aceita somente `GOLEIRO`, `ZAGUEIRO`, `LATERAL`, `MEIO_CAMPO` ou `ATACANTE`.
    O backend ignora espaços nas extremidades, aceita diferenças entre maiúsculas/minúsculas e persiste
    o valor canônico em maiúsculas. Outros valores retornam 400.
  - Jogadores já cadastrados com outra grafia são padronizados na inicialização da aplicação
    (ex.: `meia` e `Meio-Campo` viram `MEIO_CAMPO`). Valores ambíguos, como `VOLANTE` ou `PONTA`, não são
    alterados, aparecem em `elenco.posicoesDesconhecidas` e precisam ser corrigidos via `PUT /editar/jogador/{id}`.
  - O `valorMercado` é calculado automaticamente a partir da força.
  - Response (201): lista de `JogadorResponseDTO`.
- `PUT /editar/jogador/{id}` — edita jogador (**ADMIN**).
  - Request: `{ "nome": string, "posicao": string, "forca": number, "diferenciado": boolean, "identificacaoComClube": boolean, "valorMercado": number, "clubeId": number }`
  - Quando informado, `posicao` segue o mesmo vocabulário canônico do cadastro; valores inválidos retornam 400.
- `POST /buscar/jogadores` — busca filtrada.
  - Request: `{ "nome": string, "forca": number, "posicao": string }` (campos opcionais)
  - O filtro de `posicao` ignora diferenças de maiúsculas/minúsculas e espaços nas extremidades.
- `GET /buscar/clube/{clubeId}/jogadores` — elenco de um clube.
- `DELETE /excluir/jogador/{jogadorId}` — exclui jogador (**ADMIN**).

`JogadorResponseDTO`: `{ id, nome, posicao, forca, diferenciado, identificacaoComClube, nomeClube, valorMercado }`.

---

## 4. Vínculos (técnico/jogador ↔ clube)

- `POST /vinculo/tecnico-clube` — vincula técnico a clube (**ADMIN**).
  - Request: `{ "clubeId": number, "tecnicoId": number }` → `{ "mensagem": string }`
- `DELETE /vinculo/clube/{clubeId}/tecnico/{tecnicoId}/desvincular` — **ADMIN**.
- `DELETE /vinculo/clube/{clubeId}/jogador/{jogadorId}/desvincular` — **ADMIN**.
- `GET /vinculo/tecnico/{tecnicoId}/clube` — clube de qualquer técnico (**ADMIN**).
- `GET /vinculo/meu-clube` — clube derivado do JWT (**ADMIN** ou **TECNICO**).
  - Response: `{ clubeId, clubeNome, clubeEstado, clubePais, clubeSaldo }`.
  - Se o usuário não tem clube, os campos retornam `null`.

---

## 5. Países (lookup país → continente)

Necessário antes de criar campeonatos **continentais** (o continente é derivado do país).

- `POST /paises` — cadastra país (**ADMIN**).
  - Request: `{ "nome": string, "continente": Continente }`
  - Response (201): `{ "id": number, "nome": string, "continente": Continente }`
- `GET /paises` — lista países cadastrados.

`Continente`: `AMERICA_DO_SUL | AMERICA_DO_NORTE | AMERICA_CENTRAL | EUROPA | AFRICA | ASIA | OCEANIA`.

> O backend já faz seed de alguns países na primeira subida (Brasil, Argentina,
> países europeus etc.). Use `GET /paises` para ver o que existe.

---

## 6. Campeonatos

- `POST /cadastrar/campeonatos` — cria o molde do campeonato (**ADMIN**).
  - Request:
    ```json
    {
      "nome": "string",
      "pais": "string",
      "estado": "string | null",
      "abrangencia": "AbrangenciaCampeonato",
      "premiacaoCampeao": 0,
      "premiacaoVice": 0,
      "mesInicio": 3,
      "mesFim": 12,
      "tipo": "PONTOS_CORRIDOS",
      "clubes": [1, 2]
    }
    ```
  - `clubes` é opcional: se vazio/ausente, os participantes são resolvidos
    automaticamente pela **abrangência**; se informado, usa esses clubes.
  - `premiacaoVice` é opcional (só paga se informado).
  - `mesInicio` e `mesFim` (1 a 12) definem o período em que a competição é disputada
    dentro do ano da temporada. São opcionais, mas devem vir juntos e `mesFim` não pode
    ser anterior a `mesInicio` (senão retorna 400). Sem eles, a competição ocupa a
    temporada inteira.
  - `tipo` é opcional e aceita `PONTOS_CORRIDOS` ou `MATA_MATA`. O front deve informá-lo
    para campeonatos comuns. Se omitido, permanece a inferência legada pela quantidade de clubes.
  - Abrangências de copa (`COPA_NACIONAL`, `COPA_INTERNACIONAL`, `COPA_DO_MUNDO`) são sempre
    `MATA_MATA`; enviar `tipo: "PONTOS_CORRIDOS"` retorna 400. Se a quantidade não for 4, 8,
    16 ou 32, o backend cria fases de eliminação direta: uma preliminar com os clubes necessários
    para fechar a chave e entrada direta dos demais na fase seguinte. Exemplo: com 40 clubes,
    16 disputam a preliminar e 24 entram diretamente na fase de 32.
  - Response (201): `{ id, nome, tipo, clubes: string[] }`
- `POST /cadastrar/campeonatos-clubes` — mesmo comportamento da rota acima (**ADMIN**, alias).
- `PATCH /editar/campeonato/{id}/periodo` — altera o período do campeonato (**ADMIN**).
  - Request: `{ "mesInicio": number | null, "mesFim": number | null }` (mesmas regras do
    cadastro; os dois nulos removem o período e a competição passa a ocupar a temporada inteira).
  - Response: `{ id, nome, mesInicio, mesFim, edicoesAtualizadas, edicoesMantidas }`.
  - O novo período vale para as próximas edições. As edições de temporadas ainda
    `AGUARDANDO_INICIO` são recalculadas; as de temporadas em andamento ou finalizadas
    não mudam (o calendário delas já é oficial).
  - Campeonato inexistente retorna 404; período inválido retorna 400.
- `GET /buscar/campeonatos` — lista campeonatos.
  - Response: `{ id, nome, tipo: TipoCampeonato, quantidadeDeClubes, pais, mesInicio, mesFim }[]`

**`AbrangenciaCampeonato`** e o filtro de participantes de cada uma:

| Valor | Participantes elegíveis |
|---|---|
| `NACIONAL` | clubes do mesmo país |
| `ESTADUAL` | clubes do mesmo país + estado |
| `CONTINENTAL` | clubes do mesmo continente (derivado do país) |
| `MUNDIAL` | populado por campeões continentais (via vínculo de classificação) |
| `COPA_NACIONAL` | clubes do mesmo país |
| `COPA_INTERNACIONAL` | todos os clubes (sem seleções) |
| `COPA_DO_MUNDO` | apenas seleções |
| `CAMPEONATO_SELECOES` | apenas seleções |

`TipoCampeonato` (formato de disputa): `PONTOS_CORRIDOS | MATA_MATA`.

---

## 7. Regras avançadas de campeonato

Opcionais. Servem para montar competições complexas (ex.: Copa do Brasil).
Criação e exclusão exigem `ADMIN`; as consultas aceitam qualquer usuário autenticado.

### Cotas estaduais
Distribui vagas por estado, com redistribuição se faltar clube num estado.
- `POST /cotas-estaduais` — `{ "campeonatoId": number, "estado": string, "quantidade": number, "faseDeEntradaOrdem": number | null }`
- `GET /cotas-estaduais/campeonatos/{campeonatoId}`
- `DELETE /cotas-estaduais/{id}`

### Vínculos de classificação (acesso / rebaixamento)
Ligam um campeonato de origem a um destino: ao finalizar a temporada, N clubes
(melhores/piores/campeão) viram pré-classificados do destino **na temporada seguinte**.
- `POST /vinculos-classificacao`
  - `{ "campeonatoOrigemId": number, "campeonatoDestinoId": number, "quantidade": number, "sentido": SentidoClassificacao, "criterio": CriterioClassificacao, "faseDeEntradaOrdem": number | null }`
- `GET /vinculos-classificacao`
- `GET /vinculos-classificacao/campeonatos/{campeonatoId}`
- `DELETE /vinculos-classificacao/{id}`

`SentidoClassificacao`: `ACESSO | REBAIXAMENTO`.
`CriterioClassificacao`: `MELHORES | PIORES | CAMPEAO` (mata-mata só aceita `CAMPEAO`).

### Fases configuráveis de mata-mata
Permite mata-mata com várias fases, entrada escalonada e formato por fase.
- `POST /fases-campeonato` — `{ "campeonatoId": number, "ordem": number, "nome": string, "formato": FormatoFase }`
- `GET /fases-campeonato/campeonatos/{campeonatoId}`
- `DELETE /fases-campeonato/{id}`

`FormatoFase`: `JOGO_UNICO | IDA_E_VOLTA`.

---

## 8. Temporadas e Edições

Criar temporadas, adicionar campeonatos, iniciar e finalizar exige `ADMIN`. Consultas,
`avancar` e a simulação da partida do próprio clube aceitam qualquer usuário autenticado.

- `POST /temporadas` — cria temporada (**ADMIN**). Request: `{ "ano": number | null }` (ano opcional).
- `GET /temporadas` — lista.
- `GET /temporadas/{id}` — detalhe.
- `POST /temporadas/{temporadaId}/campeonatos/{campeonatoId}` — adiciona o campeonato
  à temporada (cria a edição com participantes resolvidos automaticamente).
  - Só funciona enquanto a temporada está `AGUARDANDO_INICIO` (senão 400).
  - Ordem de escolha dos participantes: primeiro os pré-classificados vindos da temporada
    anterior, depois as cotas estaduais, depois a abrangência do campeonato.
  - Se não houver clubes suficientes (ex.: Mundial sem campeões continentais), retorna
    **422** com a mensagem de que o campeonato não foi realizado naquela temporada.
- `POST /temporadas/{temporadaId}/campeonatos/{campeonatoId}/clubes` — idem, mas
  com lista explícita de clubes. Request: `{ "clubesIds": number[] }`.
- `PATCH /temporadas/{id}/iniciar` — prepara e inicia a temporada. Exige que todos os
  campeonatos tenham as rodadas geradas; gera o **calendário global** (datas de todas
  as partidas) e passa o estado para `EM_ANDAMENTO`. Depois disso o calendário é
  oficial e **não aceita novos campeonatos** (`POST .../campeonatos/...` retorna 400).
  - Retorna 400 se a temporada não está `AGUARDANDO_INICIO`, se não tem campeonatos, se
    algum campeonato não tem partidas geradas ou se as partidas de um campeonato não
    couberem no período dele. Em qualquer falha nada fica agendado.
- `PATCH /temporadas/{id}/finalizar` — finaliza a temporada. Só é possível quando todos os
  campeonatos estão concluídos e, havendo calendário, quando não restam acontecimentos
  ou partidas pendentes. Finalizar duas vezes retorna 400. Dispara a geração de
  pré-classificados e o pagamento de premiações.

`TemporadaResponseDTO`: `{ id, nome, ano, estado, dataInicio, dataAtual, dataEncerramento, calendarioGerado, campeonatos: [ { edicaoId, campeonatoId, nome, emAndamento, dataInicioPrevista, dataFimPrevista } ] }`.
`dataInicioPrevista` e `dataFimPrevista` são o período da competição naquela temporada
(nulos quando o campeonato não define `mesInicio`/`mesFim`).

`estado`: `AGUARDANDO_INICIO | EM_ANDAMENTO | FINALIZADA`. `dataAtual` é o dia em que o
universo do jogo se encontra (nunca retrocede).

> Para gerar rodadas e simular você precisa do **`edicaoId`** (vem em `campeonatos[].edicaoId`).

### Calendário e avanço automático

Fluxo recomendado: criar temporada → adicionar campeonatos → gerar rodadas de cada
edição → **iniciar** a temporada → repetir **avançar** / **disputar a partida do usuário**
até não haver pendências → **finalizar**.

- `GET /temporadas/{temporadaId}/calendario?clubeId=` — todos os acontecimentos, ordenados
  por data. `clubeId` é opcional e filtra os jogos de um clube.
- `GET /temporadas/{temporadaId}/calendario/proximo` — próximo acontecimento pendente
  (`204` quando não há pendências).
- `POST /temporadas/{temporadaId}/avancar` — conduz a temporada até o próximo acontecimento
  relevante: simula automaticamente as partidas dos outros clubes e **para** na partida do
  clube do técnico autenticado ou após atingir o limite configurado de eventos por chamada.
  Exige que o técnico esteja vinculado a um clube.
- `POST /temporadas/{temporadaId}/calendario/eventos/{eventoId}/simular` — disputa a
  partida do clube do usuário (somente o próximo acontecimento pendente, e só se envolver
  o clube do técnico). Retorna o mesmo `SimulacaoResponseDTO` da simulação por rodada.
  Clubes com técnico precisam ter escalação cadastrada, senão retorna 404 e o evento fica
  com status `ERRO` até nova tentativa.

Erros do calendário:

| Rota | HTTP | Quando |
|---|---|---|
| `avancar` | 400 | temporada não está `EM_ANDAMENTO`, calendário não gerado ou técnico sem clube |
| `avancar` | 404 | temporada não encontrada |
| `simular` | 400 | evento já concluído, não é o próximo pendente, não envolve o seu clube, ou temporada fora de andamento |
| `simular` | 404 | temporada, evento ou escalação do seu clube não encontrados |

Importante: quando um acontecimento falha durante o `avancar`, a resposta continua sendo
**HTTP 200** com `situacao: "ERRO"` e o motivo em `mensagem`. O front deve tratar esse
campo, não só o status HTTP.

Observações de uso:
- O `avancar` simula as partidas dos outros clubes com escalação automática e para nas
  partidas do clube do usuário ou ao atingir o limite de eventos da chamada. Quando retornar
  `LIMITE_ATINGIDO`, chame-o novamente para continuar. Chamá-lo sem pendências devolve
  `SEM_PENDENCIAS` com `partidasSimuladas: 0` (partidas concluídas nunca são repetidas).
- Para o clube do usuário a escalação cadastrada (`POST /escalacao`) é obrigatória.
- Em mata-mata com fases configuráveis, `POST /cadastrar/edicoes/{id}/rodadas` gera só a
  primeira fase (resposta com `totalRodadas: 1` e `totalPartidas: 0`). As fases seguintes
  surgem no calendário conforme a temporada avança.
- Se a simulação por rodada (`/simulacoes/edicoes/...`) for usada numa temporada com
  calendário, o `avancar` apenas fecha os acontecimentos dessas partidas, sem simular de novo.

`AvancoTemporadaResponseDTO`: `{ temporadaId, dataAtual, situacao, partidasSimuladas, resultados: [ { eventoId, data, campeonato, mandante, golsMandante, visitante, golsVisitante } ], proximoEvento, podeFinalizar, mensagem }`.

`situacao`: `AGUARDANDO_USUARIO` (há uma partida do seu clube para disputar), `LIMITE_ATINGIDO`
(o limite de eventos da chamada foi alcançado; chame `avancar` novamente), `SEM_PENDENCIAS`
(pode finalizar a temporada), `ERRO` (um acontecimento falhou; chame `avancar` de novo
para retomar, partidas já concluídas não se repetem) ou `DEMITIDO` (o técnico foi demitido durante o avanço;
`mensagem` explica o que fazer e o avanço só continua depois que ele escolher um novo clube, ver seção 12).
Sem clube vinculado (por exemplo, depois de uma demissão), `avancar` responde 400 com uma mensagem que aponta para `GET /diretoria/clubes-disponiveis` e `POST /diretoria/clube` (seção 12).

`EventoCalendarioResponseDTO`: `{ id, tipo, data, status, obrigatorio, edicaoId, campeonatoId, campeonatoNome, rodada, partidaId, partidaMataMata, mandanteId, mandante, visitanteId, visitante, golsMandante, golsVisitante, envolveClubeDoUsuario, mensagemErro }`.
`status`: `PENDENTE | EM_PROCESSAMENTO | CONCLUIDO | CANCELADO | ERRO`. `tipo` hoje é sempre `PARTIDA`.

Regras do calendário:
- Dois dias completos de descanso entre jogos do mesmo clube, inclusive entre competições
  diferentes.
- No início da temporada, competições mata-mata são planejadas primeiro. Datas internas são
  reservadas para cada fase futura, mesmo antes de os confrontos serem conhecidos; essas reservas
  não aparecem em `GET .../calendario` até a fase e suas partidas serem efetivamente criadas.
- As ligas são planejadas depois e podem ter seu intervalo reduzido gradualmente, nunca abaixo de
  um jogo a cada 3 dias, para contornar as datas reservadas sem violar o descanso.
- Cada competição só joga dentro do seu período (`mesInicio` a `mesFim`) e as rodadas
  acontecem em ordem. Se o calendário completo, incluindo fases futuras, não couber, `PATCH .../iniciar` retorna
  400 citando o campeonato, a quantidade de rodadas/partidas, o tamanho da janela e uma
  orientação; a transação é revertida e nada fica agendado.
- Como proteção para temporadas antigas já iniciadas, uma fase criada sem reserva pode ultrapassar
  a janela da competição até o encerramento da temporada, mantendo os 2 dias de descanso.
- Em pontos corridos as rodadas são espalhadas pelo período, com intervalo de 3 a 7 dias.
- As fases seguintes de mata-mata são agendadas automaticamente quando a fase anterior
  termina.
- A `dataAtual` começa no início da temporada e vai até o dia de cada acontecimento
  conforme a temporada avança.

---

## 9. Rodadas e Simulação

As rotas desta seção exigem `ADMIN`. A partida do clube do técnico deve usar a rota
`POST /temporadas/{temporadaId}/calendario/eventos/{eventoId}/simular`.

- `POST /cadastrar/edicoes/{id}/rodadas` — gera as rodadas da edição (o `{id}` é o edicaoId).
  - Response: `{ edicaoId, totalRodadas, totalPartidas, grupos: [ { nome, clubes: string[] } ] }`
- `POST /simulacoes/edicoes/{edicaoId}/rodadas/{rodadaId}/simulacoes` — simula uma rodada.
  - Response: lista de `SimulacaoResponseDTO` (uma por partida).
  - Efeitos colaterais financeiros: credita **bilheteria** ao mandante de cada jogo;
    a cada 6 rodadas cobra **salários**; na última rodada define o campeão e paga **premiação**.
  - Em mata-mata com fases configuráveis, o avanço de fase é automático após a rodada.
- `POST /simulacoes` — simula uma partida avulsa.
  - Request: `{ "clubeMandanteId": number, "clubeVisitanteId": number, "escalacaoMandanteId": number }`

Consultas de apoio:
- `GET /buscar/edicoes/{edicaoId}/rodadas` — rodadas da edição.
- `GET /buscar/rodadas-nao-finalizadas`
- `GET /buscar/buscar-tabela/edicao/{idEdicao}` — classificação.
- `GET /buscar/edicao/{id}/partidas-mata-mata` — confrontos de mata-mata.
- `GET /buscar/campeoes?edicaoId={id}` — campeões (edicaoId opcional).

`SimulacaoResponseDTO`: `{ nomeMandante, golsMandante, nomeVisitante, golsVisitante, resultado, jogadoresQueFizeramGolsMandante: string[], jogadoresQueFizeramGolsVisitante: string[], notasJogadores: [ { jogadorId, nome, nota, gols, cartoesAmarelos, cartoesVermelhos } ], melhorJogador, cartoesAmarelos: string[], cartoesVermelhos: string[] }`.

---

## 10. Escalação
Mudanças recentes (issue #78): o backend agora valida a escalação por completo. O front deve enviar a
formação e as posições compatíveis e tratar os erros 400 descritos abaixo.

- `POST /escalacao` — define a escalação do clube vinculado ao JWT. (`POST /escalacao/teste` segue as mesmas regras.)
  - Request: `{ "titulares": number[], "reservas": number[], "formacao": string }`
  - Response: `{ nomeClube, formacao, titulares: [ { nome, posicao } ], reservas: [ { nome, posicao } ] }`
  - Não envie `clubeId`; o backend sempre usa o vínculo atual do técnico.
  - Regras:
    - `titulares`: exatamente 11 IDs. `reservas`: exatamente 6 IDs.
    - Nenhum jogador repetido, nem dentro da lista nem entre titulares e reservas.
    - Todos os jogadores precisam pertencer ao clube autenticado.
    - `formacao`: `"4-4-2"`, `"4-3-3"` ou `"3-5-2"` (obrigatório; espaços nas extremidades são ignorados).
    - Os 11 titulares devem bater exatamente com a formação. Setores por posição:

      | Setor | Valores de `posicao` |
      |---|---|
      | Goleiro | `GOLEIRO` |
      | Defensor | `ZAGUEIRO`, `LATERAL` |
      | Meio-campo | `MEIO_CAMPO` |
      | Atacante | `ATACANTE` |

      | Formação | Goleiro | Defensores | Meio-campo | Atacantes |
      |---|---|---|---|---|
      | `4-4-2` | 1 | 4 | 4 | 2 |
      | `4-3-3` | 1 | 4 | 3 | 3 |
      | `3-5-2` | 1 | 3 | 5 | 2 |

    - Os reservas podem ser de qualquer posição.
    - Titular com posição fora da tabela acima é rejeitado.
    - Antes de cada partida, o backend valida novamente a escalação persistida. Uma venda, desvinculação,
      mudança de posição ou escalação legada que deixe as regras inválidas torna a escalação inválida.
      Nas partidas do usuário (que exigem escalação cadastrada) a partida é recusada com 400 e o técnico
      precisa cadastrar uma nova escalação. Nas demais partidas, a escalação inválida é substituída por
      uma escalação automática, para que a temporada não pare por causa de outro clube.
    - Escalações automáticas usam `formacaoRecomendada`, podendo escolher `4-4-2`, `4-3-3` ou `3-5-2`.
      Se o elenco não permitir nenhuma formação, os titulares que faltam em um setor são completados
      pelos melhores jogadores restantes. Clubes com menos de 11 jogadores não conseguem jogar:
      a partida é recusada com 400 e a mensagem orienta a buscar reforços.
  - Erros:
    - 400: quantidade errada, formação inválida ou ausente, jogador repetido, ID nulo, falta de goleiro,
      composição que não bate com a formação, posição não reconhecida. O texto vem em `detail`
      (ex.: `A formação 4-3-3 exige 3 titular(es) no setor MEIO_CAMPO, mas foram enviados 4`).
    - 403: jogador de outro clube.
    - 404: ID de jogador inexistente.

- `GET /escalacao/disponibilidade` — informa se o elenco do clube do JWT consegue montar alguma formação.
  Serve para o front decidir entre escalar, trocar a formação ou ir ao mercado.
  - Response:
    ```json
    {
      "situacao": "ESCALAVEL",
      "totalJogadores": 18,
      "minimoJogadores": 17,
      "elenco": {
        "goleiros": 2,
        "defensores": 6,
        "meioCampistas": 6,
        "atacantes": 4,
        "posicoesDesconhecidas": 0
      },
      "formacaoRecomendada": "4-4-2",
      "formacoes": [
        {
          "formacao": "4-4-2",
          "viavel": true,
          "faltamGoleiros": 0,
          "faltamDefensores": 0,
          "faltamMeioCampistas": 0,
          "faltamAtacantes": 0,
          "faltamReservas": 0
        },
        {
          "formacao": "4-3-3",
          "viavel": true,
          "faltamGoleiros": 0,
          "faltamDefensores": 0,
          "faltamMeioCampistas": 0,
          "faltamAtacantes": 0,
          "faltamReservas": 0
        },
        {
          "formacao": "3-5-2",
          "viavel": true,
          "faltamGoleiros": 0,
          "faltamDefensores": 0,
          "faltamMeioCampistas": 0,
          "faltamAtacantes": 0,
          "faltamReservas": 0
        }
      ]
    }
    ```
  - `situacao`: `ESCALAVEL` (pelo menos uma formação viável) ou `BUSCAR_REFORCOS` (nenhuma formação viável).
  - Uma formação é `viavel` quando o clube tem jogadores suficientes em cada setor e pelo menos 17 jogadores
    no total (11 titulares + 6 reservas). Os campos `faltam*` dizem quantos jogadores faltam em cada setor
    e `faltamReservas` quantos faltam além dos titulares para chegar a 17.
  - `elenco.posicoesDesconhecidas` informa jogadores legados com posição fora do vocabulário canônico.
    Eles contam no total e podem ser reservas, mas precisam ser editados para ocupar um setor titular.
  - `formacaoRecomendada`: a formação viável de menor ordem na lista (4-4-2, 4-3-3, 3-5-2) ou, se nenhuma for
    viável, a que exige menos reforços. A geração automática usa essa formação quando ela é viável.
  - Fluxo sugerido para o front:
    1. Chamar `GET /escalacao/disponibilidade` ao abrir a tela de escalação.
    2. Se a formação escolhida tiver `viavel: true`, permitir a escalação normalmente.
    3. Se a escolhida for inviável mas outra for viável, pedir ao usuário que troque a formação
       (ou sugerir `formacaoRecomendada`).
    4. Se `situacao` for `BUSCAR_REFORCOS`, bloquear a escalação e direcionar para o mercado
       (`/transferencias/comprar`), mostrando quantos jogadores faltam por setor.
    5. Validar no cliente as mesmas regras (11/6, setores) para evitar erros 400 evitáveis.
---

## 11. Financeiro

- `POST /transferencias/comprar` — compra um jogador para o clube vinculado ao JWT.
  - Request: `{ "jogadorId": number }`
  - Response: `{ idTransacao, clubeId, jogadorId, descricao, valorTransacao, data }`
  - Valida saldo suficiente e recusa a compra de um jogador que já pertence ao clube autenticado.
  - Não envie `clubeId`; o backend sempre usa o vínculo atual do técnico.
- `POST /transferencias/jogadores/{id}/vender` — venda automática de jogador do próprio clube.
  - O sistema escolhe o comprador. Tentar vender jogador adversário retorna 403.
  - Response: `{ jogadorId, nomeJogador, clubeAnterior, clubeComprador, valorTransacao, motivoEscolhaComprador }`
- `GET /financeiro/meu-clube/extrato` — extrato do clube derivado do JWT.
  - Response: `{ clubeId, clubeNome, saldoAtual, transacoes: [ { id, valor, categoria, descricao, jogadorId, data } ] }`
- `GET /financeiro/clubes/{clubeId}/extrato` — extrato de qualquer clube (**ADMIN**).
  - Response igual ao extrato do próprio clube.

- `GET /financeiro/meu-clube?ultimasTransacoes=50&mesesProjecao=12` — painel financeiro do clube do
  técnico logado (para gráficos e projeções). Retorna 400 se o técnico não tem clube.
- `GET /financeiro/clubes/{clubeId}/painel?ultimasTransacoes=50&mesesProjecao=12` — mesmo payload para qualquer clube (**ADMIN**).
  - `ultimasTransacoes` é limitado a 0..500 e `mesesProjecao` a 1..24.
  - Response (`PainelFinanceiroClubeResponseDTO`):
    - `clube`: `{ id, nome, saldoAtual, saldoAntesDosRegistros, precoIngresso, precoEfetivo, usaPrecoPadrao, temTecnico }`
    - `dataAtualDoJogo`: data da temporada em andamento (pode ser `null`).
    - `resumoGeral`: `{ totalReceitas, totalDespesas, resultado, quantidade, primeiraData, ultimaData }`
    - `porCategoria[]`: `{ categoria, receitas, despesas, liquido, quantidade }`
    - `porTemporada[]`: `{ temporadaId, ano, receitas, despesas, resultado, quantidade }` (`temporadaId` `null` = lançamentos antigos sem temporada)
    - `evolucaoMensal[]`: `{ mes: "yyyy-MM", receitas, despesas, resultado, saldoAcumulado, liquidoPorCategoria: { CATEGORIA: valor } }` (série para gráfico de linha/barras)
    - `ultimasTransacoes[]`: `{ id, valor, categoria, descricao, jogadorId, data, dataJogo, temporadaId, saldoApos }` (mais recente primeiro)
    - `elenco`: `{ quantidade, valorTotal, valorMedio, forcaMedia, folhaPorCiclo, cotaTvPorCiclo, patrocinioPorCiclo, maioresSalarios[10]: { id, nome, posicao, forca, valorMercado, salarioPorCiclo } }`
    - `endividamento`: `{ divida, limite, margem, percentualDoLimiteUsado, risco: SEM_DIVIDA|BAIXO|MEDIO|ALTO|CRITICO, tecnicoPodeSerDemitido }`. `tecnicoPodeSerDemitido` é só um alerta ("dívida acima do limite com técnico vinculado"): a demissão efetiva depende da confiança da diretoria (seção 12).
    - `projecao`: `{ disponivel, motivo, premissas, itens[], porMes[], saldoFinalProjetado, totalReceitas, totalDespesas, premiosPotenciais[], cicloPadrao }`
      - `itens[]`: `{ data, categoria, valor, descricao, saldoProjetado }` (valor negativo = despesa).
      - `porMes[]`: `{ mes, receitas, despesas, resultado, saldoProjetado }`.
      - `disponivel=false` quando não há temporada em andamento com calendário gerado; nesse caso
        `cicloPadrao` (`{ cotaTv, patrocinio, salario, bilheteriaMediaPorJogo, bilheteriaEstimadaPorCiclo, resultadoEstimado }`)
        ainda serve para uma estimativa por ciclo de rodadas.
      - `premiosPotenciais` NÃO entra no saldo projetado (só se o clube ganhar).

`CategoriaTransacao`: `TRANSFERENCIA | PREMIACAO | SALARIO | BILHETERIA | AJUSTE | COTA_TV | PATROCINIO`.

**Regras financeiras automáticas (o front não dispara, mas deve exibir/explicar):**
- **Bilheteria**: a cada partida simulada, o mandante recebe `precoIngresso × público`.
  O público é estimado pela média de força dos dois times (teto de 100.000; jogos
  entre times fortes rendem mais, disparidade grande reduz o público). Sem
  `precoIngresso` cadastrado, não há receita.
- **Receitas institucionais (todos os clubes, com ou sem técnico)**: no mesmo ciclo do salário
  (a cada 6 rodadas), antes da folha, cada clube recebe `COTA_TV` (1,1%) e `PATROCINIO` (0,8%)
  do valor de mercado do elenco. As taxas ficam em `futmaneger.financeiro.*` no `application.properties`.
- **Ingresso padrão**: clube **sem técnico** e sem `precoIngresso` usa o preço padrão (50) na
  bilheteria. Clube de usuário com preço 0 continua sem bilheteria.
- **Salários**: a cada 6 rodadas, cada clube paga 2% da soma do valor de mercado do
  elenco. O saldo pode ficar negativo (dívida). A dívida em nível `ALTO` ou `CRITICO` reduz a confiança
  da diretoria no técnico, e a demissão acontece quando a confiança chega a zero (ver seção 12).
- **Premiação**: ao finalizar a edição, o campeão recebe `premiacaoCampeao` e, se
  informado, o vice recebe `premiacaoVice`.

---

## 12. Diretoria: metas, confiança e demissão
Somente clubes com técnico vinculado recebem metas. Todas as rotas `/diretoria/**` são exclusivas do perfil
`TECNICO` (um token `ADMIN` recebe 403) e derivam o técnico do JWT.
**Como funciona (o front não dispara nada disso, apenas exibe):**
- **Metas**: ao iniciar a temporada, cada clube com técnico recebe uma meta por campeonato disputado e uma
  meta geral. A meta do campeonato depende da posição de força do clube entre os participantes da edição
  (média dos 11 melhores jogadores). O snapshot de força é gravado na criação e nunca recalculado.
  - Pontos corridos: `TITULO`, `TOP_4`, `MEIO_TABELA`, `EVITAR_ZONA_BAIXA` (não há rebaixamento; a zona baixa
    é o último quarto da tabela).
  - Mata-mata: `TITULO`, `SEMIFINAL`, `QUARTAS`, `PRIMEIRA_FASE`. Em copas com fases configuradas, a meta
    considera a fase em que o clube entra.
  - Meta geral: `ELENCO` (força média do elenco sobe um valor fixo; para elenco abaixo da mediana) ou
    `ARRECADACAO` (soma das receitas supera a da temporada anterior, ou um valor-base na primeira).
  - As metas de campeonato são avaliadas quando a edição encerra, ou antes, quando o clube é eliminado do mata-mata; a geral, quando a temporada é finalizada.
    Ao trocar de clube ou ser demitido, as metas abertas viram `CANCELADA`.
- **Confiança da diretoria** (0 a 100, começa em 60; os valores desta seção são os padrões e ficam em properties): sobe e desce com o resultado das metas, a dívida
  (`ALTO` e `CRITICO`, nas rodadas de cobrança de salário), sequência de derrotas e goleadas sofridas.
  Cada variação fica no histórico, e o mesmo fato nunca é aplicado duas vezes.
  - Nos primeiros jogos após assumir um clube há carência: a confiança não cai abaixo de um piso.
  - Abaixo de 40 chega uma mensagem `AVISO`; abaixo de 20, um `ULTIMATO` (uma vez por faixa).
  - Com confiança zero o técnico é demitido automaticamente e fica sem clube.
- **Pós-demissão**: o técnico escolhe um novo clube entre as opções oferecidas. O clube que o demitiu não
  aparece até o fim da temporada em que ocorreu a demissão. `POST /temporadas/{id}/avancar` responde 400
  com uma mensagem apontando para essas rotas enquanto a escolha não for feita.
**Como o front detecta a demissão (não há push; é preciso consultar):**
- Depois de qualquer ação que simule jogos (`POST /temporadas/{id}/avancar`, `POST /temporadas/{id}/calendario/eventos/{eventoId}/simular`), consulte
  `GET /diretoria/mensagens?apenasNaoLidas=true`. Uma mensagem `DEMISSAO` indica que o técnico foi demitido; `AVISO` e `ULTIMATO` indicam confiança baixa.
- `GET /vinculo/meu-clube` responde 200 com todos os campos `null` quando o técnico está sem clube.
- Rotas que dependem do clube (`/escalacao`, `/transferencias/*`, `/financeiro/meu-clube*`, `/diretoria/metas`, `/diretoria/confianca`)
  respondem 400 enquanto o técnico estiver sem clube.
- A demissão pode acontecer no meio de `POST /temporadas/{id}/avancar`. Nesse caso a resposta traz `situacao: "DEMITIDO"` e uma `mensagem` com o clube e as rotas a usar.
  Já as partidas simuladas até ali vêm em `resultados`. Se a demissão ocorrer ao simular a própria partida (`.../simular`), não há sinal na resposta: a chamada seguinte responde 400, então consulte as mensagens.
**Rotas:**
- `GET /diretoria/metas` — metas do clube atual na temporada em andamento. 400 se o técnico não tem clube.
  - Response (`MetasDiretoriaResponseDTO`): `{ clubeId, clubeNome, temporadaId, campeonatos[], geral }`.
  - `campeonatos[]`: `{ id, edicaoId, campeonato, alvo, descricao, status, peso, forcaMedia, posicaoForca, tamanhoCampo }`.
  - `geral` (pode ser `null`): `{ id, tipo: ELENCO|ARRECADACAO, descricao, status, valorBase, valorAlvo }`.
  - `status`: `EM_ANDAMENTO | CUMPRIDA | FALHOU | CANCELADA` (canceladas não são retornadas).
- `GET /diretoria/confianca` — confiança atual e histórico (mais recente primeiro). 400 se não tem clube.
  - Response (`ConfiancaResponseDTO`): `{ clubeId, clubeNome, valor, faixa: NORMAL|AVISO|ULTIMATO, emCarencia, jogosDesdeVinculo, historico[] }`.
  - `historico[]`: `{ impacto, confiancaResultante, motivo, descricao, criadoEm }`.
- `GET /diretoria/mensagens?apenasNaoLidas=false` — caixa de mensagens da diretoria, da mais recente para a mais antiga.
  - Response: `MensagemDiretoriaResponseDTO[]` com `{ id, tipo, titulo, texto, clubeId, temporadaId, divida, limiteDivida, confianca, criadaEm, lida }`.
  - `tipo`: `METAS_TEMPORADA | AVISO | ULTIMATO | DEMISSAO | META_CUMPRIDA | META_FALHOU`.
- `PATCH /diretoria/mensagens/{id}/lida` — marca a mensagem como lida. 404 se não for do técnico.
- `GET /diretoria/clubes-disponiveis` — opções de novo clube. Lista vazia quando não há demissão pendente.
  - Response: `ClubeDisponivelResponseDTO[]` com `{ clubeId, nome, estado, pais, derrotasSeguidas, riscoFinanceiro, divida, motivo }`.
  - `motivo`: `DERROTAS_SEGUIDAS | FINANCAS` (clubes sem técnico em situação ruim) ou `LIVRE` (sem clubes em
    crise, a lista passa a trazer os clubes livres). No máximo 5 opções.
- `POST /diretoria/clube` — assume um dos clubes oferecidos. Request: `{ "clubeId": number }`.
  400 se não há demissão pendente, se o técnico já tem clube ou se o clube não está entre as opções.
  Como `/vinculo/**` é exclusivo de `ADMIN`, esta é a rota que o técnico demitido usa para voltar ao jogo.
`futmaneger.diretoria.*` no `application.properties` ajusta confiança inicial, limites de aviso e ultimato,
carência, impactos, faixas e alvos de meta (`alvos-pontos-corridos` e `alvos-mata-mata`) e quantidade de opções.
---
## Tabela de endpoints (referência rápida)

`JWT` aceita `ADMIN` e `TECNICO`. `ADMIN` indica rota exclusiva; um token `TECNICO` recebe HTTP 403. `TECNICO` indica rota exclusiva do técnico; um token `ADMIN` recebe HTTP 403.

| Método | Path | Auth | Descrição |
|---|---|---|---|
| POST | `/api/auth/registrar` | público | Cria conta `TECNICO` |
| POST | `/api/auth/login` | público | Login (retorna token) |
| POST | `/cadastrar/clubes` | ADMIN | Cadastra clube |
| POST | `/cadastrar/jogadores` | ADMIN | Cadastra jogadores (lote) |
| POST | `/cadastrar/campeonatos` | ADMIN | Cria campeonato |
| POST | `/cadastrar/campeonatos-clubes` | ADMIN | Cria campeonato (alias) |
| POST | `/cadastrar/edicoes/{id}/rodadas` | ADMIN | Gera rodadas da edição |
| PUT | `/editar/jogador/{id}` | ADMIN | Edita jogador |
| PUT | `/editar/clube/{id}` | ADMIN | Edita clube |
| PATCH | `/editar/campeonato/{id}/periodo` | ADMIN | Altera o período (meses) do campeonato |
| PUT | `/editar/tecnico/{id}` | ADMIN | Edita técnico |
| PATCH | `/editar/clube-saldo` | ADMIN | Ajusta saldo do clube |
| GET | `/buscar/clubes` | JWT | Lista clubes |
| GET | `/buscar/tecnicos` | ADMIN | Lista técnicos |
| POST | `/buscar/jogadores` | JWT | Busca jogadores (filtro) |
| GET | `/buscar/clube/{clubeId}/jogadores` | JWT | Elenco do clube |
| GET | `/buscar/campeonatos` | JWT | Lista campeonatos |
| GET | `/buscar/buscar-tabela/edicao/{idEdicao}` | JWT | Tabela da edição |
| GET | `/buscar/edicao/{id}/partidas-mata-mata` | JWT | Partidas de mata-mata |
| GET | `/buscar/campeoes?edicaoId=` | JWT | Campeões |
| GET | `/buscar/rodadas-nao-finalizadas` | JWT | Rodadas pendentes |
| GET | `/buscar/edicoes/{edicaoId}/rodadas` | JWT | Rodadas da edição |
| POST | `/temporadas` | ADMIN | Cria temporada |
| GET | `/temporadas` | JWT | Lista temporadas |
| GET | `/temporadas/{id}` | JWT | Detalhe da temporada |
| POST | `/temporadas/{temporadaId}/campeonatos/{campeonatoId}` | ADMIN | Adiciona campeonato (auto) |
| POST | `/temporadas/{temporadaId}/campeonatos/{campeonatoId}/clubes` | ADMIN | Adiciona campeonato (lista) |
| PATCH | `/temporadas/{id}/iniciar` | ADMIN | Gera o calendário e inicia a temporada |
| GET | `/temporadas/{temporadaId}/calendario` | JWT | Lista os acontecimentos do calendário |
| GET | `/temporadas/{temporadaId}/calendario/proximo` | JWT | Próximo acontecimento pendente |
| POST | `/temporadas/{temporadaId}/avancar` | JWT | Avança até a próxima partida do usuário |
| POST | `/temporadas/{temporadaId}/calendario/eventos/{eventoId}/simular` | JWT | Disputa a partida do usuário |
| PATCH | `/temporadas/{id}/finalizar` | ADMIN | Finaliza temporada |
| POST | `/simulacoes` | ADMIN | Simula partida avulsa |
| POST | `/simulacoes/edicoes/{edicaoId}/rodadas/{rodadaId}/simulacoes` | ADMIN | Simula rodada |
| POST | `/escalacao` | JWT | Define escalação do clube autenticado |
| GET | `/escalacao/disponibilidade` | JWT | Informa formações viáveis e reforços necessários |
| POST | `/transferencias/comprar` | JWT | Compra jogador para o clube autenticado |
| POST | `/transferencias/jogadores/{id}/vender` | JWT | Vende jogador do clube autenticado |
| GET | `/financeiro/clubes/{clubeId}/extrato` | ADMIN | Extrato financeiro |
| GET | `/financeiro/meu-clube` | JWT | Painel financeiro do clube autenticado |
| GET | `/financeiro/meu-clube/extrato` | JWT | Extrato financeiro do clube autenticado |
| GET | `/financeiro/clubes/{clubeId}/painel` | ADMIN | Painel financeiro de qualquer clube |
| GET | `/diretoria/metas` | TECNICO | Metas do clube atual na temporada em andamento |
| GET | `/diretoria/confianca` | TECNICO | Confiança da diretoria e histórico de variações |
| GET | `/diretoria/mensagens` | TECNICO | Caixa de mensagens da diretoria |
| PATCH | `/diretoria/mensagens/{id}/lida` | TECNICO | Marca mensagem como lida |
| GET | `/diretoria/clubes-disponiveis` | TECNICO | Opções de novo clube após demissão |
| POST | `/diretoria/clube` | TECNICO | Assume um dos clubes oferecidos |
| POST | `/paises` | ADMIN | Cadastra país |
| GET | `/paises` | JWT | Lista países |
| POST | `/vinculo/tecnico-clube` | ADMIN | Vincula técnico a clube |
| DELETE | `/vinculo/clube/{clubeId}/tecnico/{tecnicoId}/desvincular` | ADMIN | Desvincula técnico |
| DELETE | `/vinculo/clube/{clubeId}/jogador/{jogadorId}/desvincular` | ADMIN | Desvincula jogador |
| GET | `/vinculo/tecnico/{tecnicoId}/clube` | ADMIN | Clube de qualquer técnico |
| GET | `/vinculo/meu-clube` | JWT | Clube derivado do token |
| POST | `/vinculos-classificacao` | ADMIN | Cria vínculo de classificação |
| GET | `/vinculos-classificacao` | JWT | Lista vínculos |
| GET | `/vinculos-classificacao/campeonatos/{campeonatoId}` | JWT | Vínculos por campeonato |
| DELETE | `/vinculos-classificacao/{id}` | ADMIN | Remove vínculo |
| POST | `/cotas-estaduais` | ADMIN | Cria cota estadual |
| GET | `/cotas-estaduais/campeonatos/{campeonatoId}` | JWT | Cotas por campeonato |
| DELETE | `/cotas-estaduais/{id}` | ADMIN | Remove cota |
| POST | `/fases-campeonato` | ADMIN | Cria fase configurável |
| GET | `/fases-campeonato/campeonatos/{campeonatoId}` | JWT | Fases por campeonato |
| DELETE | `/fases-campeonato/{id}` | ADMIN | Remove fase |
| DELETE | `/excluir/clubes/{id}` | ADMIN | Exclui clube |
| DELETE | `/excluir/tecnicos/{id}` | ADMIN | Exclui técnico |
| DELETE | `/excluir/jogador/{jogadorId}` | ADMIN | Exclui jogador |

---

## Observações técnicas para o front

- `GET /buscar/clubes` retorna `ClubeBuscaResponseDTO[]`. O técnico aninhado nunca contém senha.
- `GET /buscar/tecnicos` exige `ADMIN` e retorna `{ id, nome, email, perfil }[]`.
- `PUT /editar/tecnico/{id}` retorna `{ id, nome, email }`; senha e hash nunca saem na resposta.
- `PUT /editar/clube/{id}` retorna `tecnicoId` como número, não como entidade.
- Valores monetários são numéricos (BigDecimal no backend) — trate como decimal.
- Erros de validação retornam HTTP 400 com um corpo `ProblemDetail`
  (`{ title, detail, status, instance, timestamp }`). Campeonato não realizado
  (ex.: Mundial sem classificados suficientes) retorna HTTP 422.
- Erros do framework chegam com o status correto, também em `ProblemDetail`: JSON inválido
  ou parâmetro com tipo errado = 400, e-mail já cadastrado ou atualização concorrente = 409,
  método não suportado = 405, erro inesperado = 500.
- Token ausente, inválido ou expirado = 401. Perfil insuficiente ou tentativa de alterar
  recurso de outro clube = 403.
