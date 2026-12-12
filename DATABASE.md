# Banco de dados da FIRMA

A `GLOBAL` é a tabela de negócio desta primeira etapa. Ela guarda o cadastro do primeiro administrador, o estado da instalação e as passkeys vinculadas ao usuário. O Trator consulta o cadastro. No Mathesar, é possível editar nome, sobrenome e e-mail no mesmo registro.

## Nomenclatura

- O nome físico da tabela é `"GLOBAL"`.
- Cada coluna começa com `Global` e usa palavras em português, com inicial maiúscula e sem separadores. Exemplos: `"GlobalId"`, `"GlobalNomeUsuario"` e `"GlobalEmailUsuario"`.
- Use aspas duplas no SQL para preservar as maiúsculas e minúsculas dos identificadores no PostgreSQL.

## Campos atuais

| Coluna | Uso |
| --- | --- |
| `GlobalId` | Identificador do registro. |
| `GlobalNomeUsuario`, `GlobalSobrenomeUsuario`, `GlobalEmailUsuario` | Cadastro do usuário. |
| `GlobalUsuarioLogin` | Nome de usuário compartilhado pelas plataformas que aceitam login por usuário. |
| `GlobalServicosInstalacao` | Estado da configuração de cada serviço. |
| `GlobalIdentificadorWebAuthn`, `GlobalPasskeysUsuario` | Identificador do titular e dados públicos das credenciais. |
| `GlobalConvitesPasskey`, `GlobalDesafiosLogin`, `GlobalSessoesPasskey`, `GlobalEventosPasskey` | Dados de acesso e histórico de passkey no próprio registro. |
| `GlobalUsuarioSms` | Username gerado pelo aplicativo SMS Gateway. |
| `GlobalSenhaSms` | Password gerado pelo aplicativo SMS Gateway, armazenado com cifra. |

A GLOBAL é a única tabela física permanente no banco da FIRMA. A senha comum do cadastro fica fora do banco e a chave privada da passkey permanece no autenticador. A instalação inicial usa a definição `db/estrutura-global.sql`, sem cadeia de migrações.

Novas tabelas, inclusive técnicas, exigem aceite prévio do mantenedor, conforme o [AGENTS.md](AGENTS.md).
