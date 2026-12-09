# Homologação do acesso por passkey

A retirada do rodapé em um ambiente depende de ativar `APP_PASSKEY_NAVEGADOR=true` e configurar `APP_PASSKEY_ORIGEM` com a origem externa exata, sem caminho ou barra no fim. O piloto usa HTTPS fora do perfil `local-test`. No perfil local, use `localhost` com a porta publicada. A credencial fica vinculada ao domínio em que foi cadastrada.

| Fluxo | Autenticação | Verificação |
| --- | --- | --- |
| Entrada, Trator e telas administrativas | Passkey e cookie `afirma_passkey`. Sessão absoluta de 24 horas. | Abrir rotas sem sessão redireciona a Entrar. Depois do login as telas abrem sem chave, JWT ou senha. Sair invalida o acesso. |
| APIs administrativas chamadas pela tela | Cookie de sessão. Escritas exigem a origem configurada. | Listar dados da própria empresa. Confirmar que outro cliente e origens diferentes não recebem acesso. |
| Integrações | JWT e chave de API conforme o contrato da rota. | Executar uma chamada com credenciais válidas. A resposta não cria sessão de navegador. |
| Convites e verificação pública | Código de acesso do destinatário e regras da rota pública. | Em uma janela sem sessão administrativa, abrir convite, assinar e baixar PDF final. |

## Ambiente de teste

```sh
APP_PASSKEY_NAVEGADOR=true APP_PASSKEY_ORIGEM=http://localhost:8086 \
  ASSINEAI_URL_PUBLICA=http://localhost:8086 \
  .agents/skills/iniciar-tarefas/scripts/up-worktree-env.sh "$PWD" 6
```

Abra [aFIRMA local](http://localhost:8086/) e use o [Mailpit](http://localhost:8030/) para consultar os e-mails de teste. As duas origens precisam corresponder ao endereço aberto no navegador para que o cadastro por passkey e o convite público aceitem as escritas. Use uma conta ativa, com e-mail único, vínculo com a empresa e permissões administrativas. O cadastro envia um link de uso único válido por 15 minutos.

1. No Chrome com a extensão Bitwarden desbloqueada, abra **Entrar** e solicite o convite. Abra o link nessa mesma origem e salve a passkey no cofre. Entre, saia, entre novamente e verifique as telas do Trator.
2. Em uma conta descartável, simule a expiração no banco de teste alterando somente `expira_em` da sessão selecionada. Confirme que uma rota administrativa volta a exigir login. Faça uma nova sessão, revogue a credencial e confirme que a sessão existente perde acesso.
3. Com uma conta de teste autorizada, crie um envelope e gere um convite. Conclua a assinatura em outra sessão de navegador e baixe o PDF final. Valide as integrações com contas e credenciais próprias de homologação.

O roteiro automatizado `src/test/js/passkey-piloto.browser.cjs` recebe pela entrada padrão um link de cadastro de uma conta descartável e usa o autenticador virtual do Chrome. Rode com Playwright disponível e `CHROME_BIN` apontando para o Chrome se ele estiver fora do caminho padrão. Use um convite diferente para validar com Bitwarden.

## Recuperação e reversão

- O operador de identidade usa `scripts/administrar-passkeys.sh listar|emitir|recuperar|revogar` com o ID confirmado da conta. O comando `recuperar` invalida as credenciais daquele usuário e emite um novo convite. Faça a entrega do link pelo canal autorizado.
- Antes de ativar o novo acesso no ambiente de uso, confirme que os operadores necessários conseguiram cadastrar uma passkey, que o SMTP entrega os convites e que a equipe consegue recuperar uma conta. Registre o aceite com Bitwarden na issue #264.
- Se for necessário reverter durante a migração, volte a configuração anterior de `APP_PASSKEY_NAVEGADOR` e reinicie o serviço. Preserve as tabelas de credenciais e sessões, os registros históricos e as credenciais das integrações. Reative após restabelecer o cadastro e o login no ambiente de teste.
