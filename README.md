# futManeger

Gerenciador de futebol.

## Configuração do JWT

A aplicação exige a variável de ambiente `FUTMANEGER_SECURITY_JWT_SECRET`. Defina nela um segredo aleatório em Base64 com pelo menos 32 bytes antes de iniciar o backend.

A variável opcional `FUTMANEGER_SECURITY_JWT_EXPIRATION` aceita uma duração ISO-8601. O valor padrão é `PT24H`.

Para criar o primeiro administrador, defina `FUTMANEGER_SECURITY_ADMIN_EMAIL` com o e-mail de uma conta já cadastrada. A aplicação promove essa conta somente quando ainda não existe um perfil `ADMIN`.
