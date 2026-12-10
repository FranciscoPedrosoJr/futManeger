# futManeger

Gerenciador de futebol.

## Configuração de segurança

A aplicação exige `FUTMANEGER_SECURITY_JWT_SECRET` antes de iniciar o backend. O valor deve ser um segredo aleatório em Base64 com pelo menos 32 bytes. Trocar esse segredo invalida todos os tokens emitidos anteriormente.

`FUTMANEGER_SECURITY_JWT_EXPIRATION` é opcional e aceita uma duração ISO-8601. O valor padrão é `PT24H`.

A aplicação também exige que exista pelo menos um perfil `ADMIN`. Para promover uma conta existente, defina:

```text
FUTMANEGER_SECURITY_ADMIN_EMAIL=admin@example.com
```

Em uma base vazia, a aplicação cria o primeiro administrador antes de aceitar requisições. Defina:

```text
FUTMANEGER_SECURITY_ADMIN_EMAIL=admin@example.com
FUTMANEGER_SECURITY_ADMIN_NAME=Administrador
FUTMANEGER_SECURITY_ADMIN_PASSWORD=<senha com pelo menos 12 caracteres>
```

`FUTMANEGER_SECURITY_REQUIRE_ADMIN=false` desativa essa exigência. Use essa opção somente em testes ou ambientes isolados.

O contrato atualizado da API fica em [`docs/api-contract.md`](docs/api-contract.md).

## Testes

```bash
cd futmaneger
mvn clean test
```
