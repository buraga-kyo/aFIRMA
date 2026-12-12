# aFIRMA

aFIRMA é um acrônimo recursivo para **a firma máxima**. A FIRMA reúne projetos de ERP e CRM de código aberto em uma instalação por empresa. Cada serviço roda em Docker, tem endereço próprio e se integra por API ou webhook.

O [Trator](TRATOR.md) é a interface da tabela `GLOBAL`. A etapa atual cobre a instalação inicial, o acesso por passkey e a consulta dos dados cadastrais no Trator. A assinatura digital é a primeira entrega funcional prevista e está em revisão. [Escopo e critérios de aceite](PRD.md)

![Trator da FIRMA](trator.png)

## Instalação local

Use Git, Docker e Docker Compose v2.24.4 ou mais recente.

```bash
git clone https://github.com/buraga-kyo/aFIRMA.git
cd aFIRMA
docker compose -f compose.local.yaml up -d --build
```

A primeira subida baixa as imagens, compila a aplicação e prepara os bancos dos serviços. Por padrão, as portas publicadas ficam acessíveis apenas no computador que executa o Docker. Os dados ficam em volumes Docker.

![Página inicial da FIRMA](pagina_inicial.png)

### Primeira instalação

1. No computador que executa o Docker, abra a [página inicial](http://localhost:8081/) e clique em **Entrar**. Revise os dados do primeiro administrador.
2. Em **Vincular o Android**, conecte o SMS e o WhatsApp se quiser usar esses canais. Cada canal tem sua própria opção de pular.
3. Informe o usuário do cadastro e a senha dos demais serviços. O guia cria ou confirma as contas no DocuSeal, Chatwoot e Mathesar. No Mathesar, a conexão **FIRMA** já aponta para o banco da aplicação.
4. Cadastre a [passkey](PASSKEYS.md) com o Bitwarden. Ao concluir, o guia abre o Trator. Nos próximos acessos, **Entrar** abre a tela de login por passkey.

### SMS e WhatsApp

- **SMS.** No Android, instale o [APK oficial do SMS Gateway](https://github.com/capcom6/android-sms-gateway/releases/latest/download/app-release.apk). Use o mesmo Wi-Fi do computador. Em **SETTINGS → Cloud Server**, informe o **API URL** e o **Private Token** exibidos no guia. Em **HOME**, ative **Cloud server**, toque em **START SERVICE** e confirme **Sign Up** se aparecer. Cole o **Username** e o **Password** gerados na seção **Cloud Server** e clique em **Testar conexão**. O teste não envia SMS. Para disponibilizar o endereço HTTPS no Wi-Fi, configure [o servidor privado no ambiente local](PRD.md#instalação-inicial).
- **WhatsApp.** Clique em **Gerar QR code**. No celular, abra **Aparelhos conectados → Conectar um aparelho** e leia o QR code. A ponte Baileys guarda a sessão no seu volume Docker.

### Serviços locais

| Serviço | Endereço padrão | Uso na instalação |
| --- | --- | --- |
| aFIRMA | [Página inicial](http://localhost:8081/) | Guia, login e acesso ao Trator. |
| DocuSeal | [Interface](http://localhost:3000/) | O guia configura a conta inicial. Para o conector de templates, configure `APP_DOCUSEAL_API_KEY`. |
| Chatwoot | [Interface](http://localhost:3100/) | O guia cria ou permite vincular uma conta existente. A caixa de entrada usa as variáveis `APP_CHATWOOT_*` de [.env.example](.env.example). |
| SMS Gateway | [Estado do servidor](http://localhost:3001/health) | O aparelho é cadastrado em **Vincular o Android**. |
| Mathesar | [Interface](http://localhost:8000/) | Abra a conexão **FIRMA** e consulte ou edite os dados permitidos na `GLOBAL`. |
| bpmn-js | [Modelador](http://localhost:3201/) | Editor BPMN. |
| Maily | [Editor](http://localhost:3202/playground) | Playground de edição disponível sem conta. |
| Mailpit | [Caixa de e-mail](http://localhost:8025/) | E-mails de teste do ambiente local. |

Ajuste as portas e integrações em `.env` usando [.env.example](.env.example) como referência. Ao mudar a porta da FIRMA, mantenha a origem de passkey consistente com o endereço usado no navegador.

### Operação local

```bash
docker compose -f compose.local.yaml ps -a
docker compose -f compose.local.yaml logs --tail=100
docker compose -f compose.local.yaml down
```

`down` para o ambiente e preserva os volumes. Quando habilitado em um projeto Docker local dedicado, **Reiniciar configuração** apaga os volumes da FIRMA e dos serviços e recria o ambiente. Isso remove contas, arquivos, passkeys e vínculos armazenados no projeto. [Como habilitar a limpeza](PRD.md#instalação-inicial)

## Banco de dados e contribuição

- `GLOBAL` é a única tabela física permanente da aplicação. O [esquema SQL](src/main/resources/db/estrutura-global.sql) define a estrutura inicial. Os serviços integrados mantêm seus bancos nativos.
- Use `GLOBAL` para o nome da tabela e o prefixo `Global` seguido do nome do atributo em português para cada coluna, como `GlobalNomeUsuario` e `GlobalEmailUsuario`. O usuário do SMS fica em `GlobalUsuarioSms` e a senha gerada pelo app é cifrada em `GlobalSenhaSms`.
- Obtenha o aceite explícito do mantenedor antes de criar qualquer tabela na FIRMA ou alterar este README. [Regras para contribuir](AGENTS.md)
- Reconstrua a cobertura de testes conforme os fluxos sobre a GLOBAL forem entregues. [Critérios de aceite](PRD.md#critérios-para-liberar-uma-opção)
- Para mudanças visuais, siga o [DESIGN.md](DESIGN.md) e o [guia de estilo HTML](http://localhost:8081/guia-de-estilo.html). Todo campo de senha começa oculto e inclui o botão para mostrar ou ocultar o valor.

## Documentação

- [PRD e prioridades](PRD.md)
- [Estrutura e convenções do banco](DATABASE.md)
- [Trator](TRATOR.md)
- [Acesso por passkey](PASSKEYS.md)
- [Design](DESIGN.md) e [Atomic Design](ATOMIC_DESIGN.md)
- [Integração Nostr](NOSTR.md)
- [Instruções para agentes](AGENTS.md), [iniciar-tarefas](.agents/skills/iniciar-tarefas/SKILL.md) e [grill-me](.agents/skills/grill-me/SKILL.md)
