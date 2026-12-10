# aFIRMA

A aFIRMA é uma plataforma de gestão empresarial e relacionamento com clientes (ERP e CRM) em desenvolvimento. Integra ferramentas de código aberto em uma interface comum, com regras de negócio unificadas.

A primeira entrega é a assinatura digital. Pelo Trator, é possível preparar documentos, enviar convites e acompanhar o andamento das assinaturas.

![Trator da aFIRMA](trator.png)

## Instalação local

Pré-requisitos de desenvolvimento incluem Git, Docker e Docker Compose v2.24.4 ou mais recente.

```bash
git clone https://github.com/buraga-kyo/aFIRMA.git
cd aFIRMA
docker compose -f compose.local.yaml up -d --build
```

![Página inicial da aFIRMA](pagina_inicial.png)

O primeiro boot baixa as imagens, compila a aplicação e os editores, prepara o banco do Chatwoot e importa o esquema do PostgreSQL para o Mathesar. Os dados permanecem em volumes Docker. Este ambiente usa credenciais locais e publica as portas apenas no loopback por padrão.

| Projeto | Acesso local | Configuração após subir |
| --- | --- | --- |
| aFIRMA | [Página inicial](http://localhost:8081/) | Use uma conta ativa e siga o [cadastro por passkey](PASSKEYS.md). |
| DocuSeal | [Interface](http://localhost:3000/) | Crie a conta local. Para usar a criação de templates da FIRMA, defina `APP_DOCUSEAL_API_KEY` de uma instância com a API exigida pelo conector. |
| Chatwoot | [Interface](http://localhost:3100/) | Conclua a criação da conta e da caixa de entrada. Para habilitar a integração, configure as variáveis `APP_CHATWOOT_*` em `.env` e aponte o webhook da caixa para `http://java:8081/api/chat/interno/chatwoot` na rede do Compose. |
| SMS Gateway | [Estado da API](http://localhost:3001/health) | Cadastre um Android com SIM em um endereço HTTPS acessível pelo aparelho. Configure `SMS_TOKEN_LOCAL` para o registro e `APP_ASSINATURAS_SMS_USUARIO` e `APP_ASSINATURAS_SMS_SENHA` para os envios da FIRMA. |
| Mathesar | [Interface](http://localhost:8000/) | Crie o administrador local e conecte o catálogo seguindo [Mathesar local](#mathesar-local). |
| bpmn-js | [Modelador](http://localhost:3201/) | Para editar um rascunho da FIRMA, entre no Trator de Regras de Negócio e use **Editar no bpmn-js** na regra. |
| Maily | [Editor](http://localhost:3202/playground) | A edição livre e a API de prévia funcionam sem conta. |
| Mailpit | [Caixa de e-mail](http://localhost:8025/) | Consulte os e-mails de teste enviados pela FIRMA. |

O motor usado para assinar PDF roda no Java. JSignPDF é uma referência histórica.

### Editores

O bpmn-js roda a partir do modelador de referência do projeto. A ação **Editar no bpmn-js** abre o modelador pelo endereço da FIRMA, usando a sessão atual e a API de regras para carregar e salvar o rascunho. A publicação e os vínculos das etapas continuam no Trator. O endereço direto abre o modelador para trabalhar com arquivos BPMN. [Projeto bpmn-js](https://github.com/bpmn-io/bpmn-js-examples/tree/main/modeler)

O Maily roda a aplicação web do projeto. A prévia dos modelos da FIRMA chama a API de renderização do Maily. A FIRMA guarda os próprios rascunhos e versões de e-mail. O editor direto permite testar a edição livre. Para as funcionalidades de conta e templates do próprio Maily, o projeto exige Supabase. Configure `MAILY_SUPABASE_URL` e `MAILY_SUPABASE_CHAVE_PUBLICA` em `.env` antes de reconstruir a imagem. [Projeto Maily](https://github.com/arikchakma/maily.to#contributions)

### Canais e configuração local

O WhatsApp usa a configuração externa do Compose de desenvolvimento. Para habilitá-lo, informe `APP_CHAT_BRIDGE_URL` e `APP_CHAT_BRIDGE_KEY` em `.env`. Para convites de assinatura, informe também `APP_ASSINATURAS_WHATSAPP_SESSAO`.

Se o aparelho SMS estiver fora da máquina, publique o gateway por um proxy HTTPS que alcance a porta local. Para detalhes do registro, veja o [guia do SMS Gateway](https://docs.sms-gate.app/getting-started/private-server/).

Defina as variáveis em `.env` e rode novamente o comando de inicialização para aplicar mudanças. Se o Mathesar separado estiver ativo, pare-o antes de iniciar o ambiente unificado, pois ambos usam a porta `8000`. Para personalizar portas em `.env`, ajuste `AFIRMA_DEV_PORTA`, `DOCUSEAL_PORTA`, `CHATWOOT_PORTA`, `SMS_PORTA`, `MATHESAR_PORTA`, `BPMN_PORTA` ou `MAILY_PORTA`, conforme o serviço.

Para ver o estado e os logs:

```bash
docker compose -f compose.local.yaml ps -a
docker compose -f compose.local.yaml logs --tail=100
```

`chatwoot-preparar` e `mathesar-importar` são tarefas de inicialização. O estado esperado é `Exited (0)`. Para parar o ambiente preservando os dados:

```bash
docker compose -f compose.local.yaml down
```

### Mathesar local

O [ambiente Docker unificado](#instalação-local) copia tabelas, colunas e chaves estrangeiras para o banco separado `afirma_catalogo`. Uma cópia já existente é preservada. Para iniciar apenas o Mathesar em um ambiente separado, com o PostgreSQL da aplicação rodando e as migrações aplicadas, use `scripts/importar-esquema-mathesar.sh`.

Abra [Mathesar](http://localhost:8000), crie o administrador local e conecte o banco existente com estes parâmetros.

| Campo | Valor |
| --- | --- |
| Host | `mathesar-postgres` no ambiente unificado ou `postgres` no ambiente separado |
| Porta | `5432` |
| Banco | `afirma_catalogo` |
| Usuário | `mathesar` |
| Senha | `MATHESAR_POSTGRES_SENHA`, com padrão local `mathesar-local` |
| SSL | Desativado na rede interna do Compose local |

Abra o esquema `public`, selecione `chat_atendimento` e veja as relações identificadas pelas chaves estrangeiras. As tabelas começam vazias. Alterações no Mathesar ficam na cópia.

## Documentação

- [Visão do produto e prioridades](PRD.md)
- [Manual do Trator](TRATOR.md)
- [Guia de design](DESIGN.md)
- [Atomic Design](ATOMIC_DESIGN.md)
- [Acesso por passkey](PASSKEYS.md)
- [Integração Nostr](NOSTR.md)
- [README do projeto](README.md)

### Agentes e skills

- [Instruções para agentes](AGENTS.md)
- [Skill grill-me](.agents/skills/grill-me/SKILL.md)
- [Skill iniciar-tarefas](.agents/skills/iniciar-tarefas/SKILL.md)
  - [Contratos](.agents/skills/iniciar-tarefas/references/contratos.md)
  - [Engenharia](.agents/skills/iniciar-tarefas/references/engenharia.md)
  - [Execução paralela](.agents/skills/iniciar-tarefas/references/execucao-paralela.md)
  - [Feedback](.agents/skills/iniciar-tarefas/references/feedback.md)
  - [GitHub Project](.agents/skills/iniciar-tarefas/references/github-project.md)
  - [Governança](.agents/skills/iniciar-tarefas/references/governanca.md)
  - [Revisão](.agents/skills/iniciar-tarefas/references/revisao.md)
  - [Modelo de PR](.agents/skills/iniciar-tarefas/references/template-pr.md)
  - [Testes instáveis](.agents/skills/iniciar-tarefas/references/testes-instaveis.md)
  - [Worktrees](.agents/skills/iniciar-tarefas/references/worktrees.md)
