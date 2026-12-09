# aFIRMA

A aFIRMA é uma plataforma de gestão empresarial e relacionamento com clientes (ERP e CRM) em desenvolvimento. Integra ferramentas de código aberto em uma interface comum, com regras de negócio unificadas.

A primeira entrega é a assinatura digital. Pelo Trator, é possível preparar documentos, enviar convites e acompanhar o andamento das assinaturas.

![Trator da aFIRMA](trator.png)

## Instalação local

Pré-requisitos: Git, Docker e Docker Compose.

```bash
git clone https://github.com/buraga-kyo/aFIRMA.git
cd aFIRMA
docker compose -f compose.dev.yaml up -d --build
```

Abra a [aFIRMA](http://localhost:8081/). Para acessar o Trator, use uma conta ativa e siga o [cadastro por passkey](PASSKEYS.md). Consulte os convites no Mailpit.

![Página inicial da aFIRMA](pagina_inicial.png)

| Serviço | Acesso local |
| --- | --- |
| aFIRMA | [localhost:8081](http://localhost:8081/) |
| Mailpit | [localhost:8025](http://localhost:8025/) |
| Mathesar | [localhost:8000](http://localhost:8000/), após a [instalação opcional](CATALOGO-DADOS.md) |

PostgreSQL, Redis e MinIO ficam na rede interna do Compose de desenvolvimento. DocuSeal, Chatwoot e a ponte Baileys são serviços externos. Quando instalados separadamente, use os endereços configurados em `APP_DOCUSEAL_URL`, `APP_CHATWOOT_URL` e `APP_CHAT_BRIDGE_URL`.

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
