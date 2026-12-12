# PRD.md ⟡ aFIRMA

## Visão do produto

aFIRMA é um acrônimo recursivo para **a firma máxima**.

A FIRMA é o gateway dos projetos open source de ERP e CRM. Quem opera um processo deve conseguir iniciá-lo, acompanhar suas etapas e concluí-lo na FIRMA. A regra de negócio define o objetivo, a condição para avançar em cada etapa e o que encerra o processo. Cada sistema integrado executa a parte em que se especializa.

Cada projeto integrado deve rodar via Docker e ter um endereço próprio, com um link na FIRMA para acesso direto à sua interface quando necessário. A FIRMA se comunica com os sistemas por APIs ou webhooks. A [receita do ambiente Docker](README.md#instalação-local) reúne os serviços locais em um comando.

A FIRMA é a única empresa da instalação. Usuários e sistemas integrados fazem parte da mesma operação.

O [Trator](TRATOR.md) é a interface da tabela GLOBAL. Nele, a pessoa consulta e altera registros relacionados, inicia ações e acompanha o resultado no mesmo fluxo. O [DESIGN.md](DESIGN.md) é a referência visual.

A FIRMA atende nutricionistas, advogados, médicos, pequenas empresas e artistas independentes. Antes de construir um componente, avalie projetos open source existentes pela maturidade, licença, manutenção e capacidade de integração.

## Instalação inicial

Depois de subir os serviços, o operador inicia o guia na FIRMA. O cadastro coleta uma vez os dados comuns do primeiro administrador e pede os campos específicos de cada serviço. A primeira conta da FIRMA e o cadastro da passkey seguem o fluxo da [issue #293](https://github.com/buraga-kyo/aFIRMA/issues/293).

A FIRMA cria automaticamente a conta inicial de cada serviço que exige conta, usando o mecanismo de provisionamento do serviço. Se faltar um pré-requisito ou um mecanismo de criação automática, o guia identifica o serviço bloqueado e preserva as contas já configuradas ao retomar. A instalação termina quando todas as contas exigidas estiverem prontas para login pelos links da FIRMA. O cadastro da passkey da FIRMA segue o fluxo de acesso da própria FIRMA.

Se o Chatwoot já estiver configurado, o guia permite vincular uma conta com as credenciais próprias do serviço. A conta deve administrar uma organização ativa. Se houver mais de uma, o operador escolhe qual vincular. O registro guarda o identificador da organização e do usuário confirmado pelo Chatwoot. A senha é usada durante a verificação.

Se a configuração do Chatwoot local estiver bloqueada, o operador pode escolher **Reiniciar Chatwoot local** e digitar **APAGAR CHATWOOT**. A ação apaga contas, conversas, anexos, configurações e sessões dessa instância, restaura a configuração inicial e mostra que o Chatwoot aguarda cadastro, inclusive após recarga. O guia conserva o cadastro da FIRMA e o progresso dos outros serviços.

No ambiente local dedicado, **Reiniciar configuração** apaga os volumes do projeto Docker e recria a FIRMA e os serviços. A limpeza remove cadastros, contas, passkeys, mensagens, anexos e sessões armazenados nesse ambiente. O navegador pede confirmação. O aplicativo Android e o WhatsApp ficam instalados no celular e exigem novo vínculo após a limpeza.

O Mathesar é entregue com a conexão **FIRMA** associada à conta administrativa. O guia marca o serviço como pronto após confirmar o login e abrir a `GLOBAL` pela conexão. A edição grava nome, sobrenome e e-mail diretamente no banco da FIRMA.

O guia coleta um único **Usuário**, gravado em `GlobalUsuarioLogin`. O Mathesar usa esse valor. No passo Android, o operador cola o Username e o Password gerados pelo SMS Gateway. A GLOBAL grava o usuário em `GlobalUsuarioSms` e a senha cifrada em `GlobalSenhaSms`. DocuSeal e Chatwoot usam o e-mail nos fluxos que o exigem.

Em **Vincular o Android**, o botão **Testar conexão** verifica as credenciais do SMS Gateway e se o servidor reconhece o aparelho antes de avançar. O teste não envia SMS nem grava dados.

A etapa **Vincular o Android** oferece também **Conectar WhatsApp** por QR code na ponte Baileys. O guia confirma a conexão com a ponte ou permite **Pular WhatsApp**. Pular o WhatsApp e pular o SMS são decisões independentes. A GLOBAL guarda o estado e a referência à sessão pareada. Os arquivos da Baileys ficam no volume da ponte.

A `GLOBAL` registra os dados cadastrais, o identificador da conta em cada serviço e o estado da configuração. Senhas usadas no cadastro ficam fora da `GLOBAL`. Quando uma integração precisa reter uma credencial técnica, o cofre cifra o segredo antes de persistir o valor.

### Reinício do esquema

O novo esquema substitui todas as tabelas de aplicação da FIRMA, sem migrar seus registros. O primeiro recorte é a instalação inicial. Os demais dados e fluxos serão modelados em sequência, conforme necessidades observadas.

Na instalação selecionada para o reinício, os serviços integrados mantêm seus esquemas nativos e começam com os dados da instalação anterior removidos.

O nome físico da tabela é `GLOBAL`. Cada coluna começa com `Global` e descreve o dado em português, como `GlobalNomeUsuario` e `GlobalEmailUsuario`. O guia de instalação define os primeiros campos cadastrais. Senhas de cadastro ficam fora da tabela.

Na primeira versão, as passkeys ficam dentro do registro do usuário na `GLOBAL`, na coluna `GlobalPasskeysUsuario`. A coleção começa vazia e permite cadastrar ou revogar cada credencial pelo seu identificador. O servidor guarda a chave pública e os metadados necessários para verificar a autenticação. A chave privada permanece no autenticador.

Os testes unitários do esquema anterior saem da suíte. A cobertura será reconstruída em sequência, a partir dos comportamentos entregues.

Nesta etapa, a página inicial, o guia de instalação e o Trator GLOBAL ficam disponíveis. Após entrar com passkey, o Trator mostra os dados cadastrais do usuário em uma tabela de consulta. Assinaturas, chat e demais módulos que consultavam o esquema removido ficam indisponíveis, inclusive suas rotinas em segundo plano. Cada fluxo volta quando for reconstruído sobre o novo esquema.

`GlobalServicosInstalacao` guarda o resultado de cada serviço no registro do primeiro administrador. O estado inclui o identificador da conta e, quando houver bloqueio, o motivo. `GlobalIdentificadorWebAuthn` identifica o titular para o autenticador. Visões SQL permitem que a biblioteca WebAuthn leia e grave na GLOBAL. Os desafios, convites, sessões e eventos ficam no próprio registro da GLOBAL. A credencial de SMS, quando configurada, é cifrada pelo cofre antes de ser gravada nesse registro.

## Acesso pelo navegador com passkey

**ENTRAR** na página inicial abre o login por passkey. Após autenticar, o usuário acessa o Trator com as permissões da sua conta. Com sessão ativa, pode seguir direto ao Trator. O piloto exige Bitwarden instalado e uma passkey da FIRMA cadastrada nele. O servidor verifica a credencial WebAuthn e a verificação do usuário. O fornecedor da credencial é um requisito do piloto e da homologação.

A sessão do navegador expira 24 horas após a autenticação, mesmo com atividade. Ao sair, o servidor encerra a sessão. A passkey fica cadastrada até revogação. A tela de login oferece somente passkey. O primeiro cadastro pode começar na tela de entrada e usa um convite de uso único, enviado ao e-mail de uma conta ativa, com validade de 15 minutos. O link volta à tela de entrada e solicita o cadastro ao autenticador. A recuperação de acesso usa o fluxo assistido.

As telas administrativas exigem sessão por passkey. A entrada por chave de API, JWT ou senha foi retirada dessas telas. As integrações continuam com suas credenciais próprias. Os convites públicos e a verificação de documentos seguem as regras de acesso da assinatura digital.

A liberação exige cadastro e login com Bitwarden em ambiente de teste, expiração, saída e revogação verificadas, regressão das integrações e execução do fluxo de assinatura com convite público. O [épico de acesso por passkey](https://github.com/buraga-kyo/aFIRMA/issues/259) organiza a entrega.

## Primeira entrega funcional: assinatura digital

A entrada é **+ Assinatura** no Trator. O wizard atual já prepara documentos, envia convites, oferece uma tela de assinatura e guarda histórico. A validação manual feita até aqui investigou o envio de e-mail. O fluxo completo e as demais opções do wizard ainda precisam de revisão.

1. Mapear o fluxo atual no BPMN, incluindo as etapas já implementadas, os canais de notificação, os métodos de assinatura e os pontos que ainda precisam de revisão.
2. Revisar as telas do wizard e validar primeiro o caminho por e-mail, da preparação do documento até a disponibilização do PDF final, do histórico e das evidências.
3. Revisar e liberar os demais canais e métodos um a um. Enquanto estiverem em revisão, as opções ficam visíveis e desabilitadas.

### Inventário do wizard atual

| Área | O que existe no código e entra na revisão |
| --- | --- |
| Preparação | Dados da empresa e dos signatários, documentos e campos. A criação usa `POST /api/envelopes/lote`. |
| Notificação | E-mail, WhatsApp e SMS. Os convites também podem ser compartilhados manualmente. |
| Autenticação do signatário | Assinatura na tela, códigos por e-mail, WhatsApp ou SMS e selfie. |
| Assinatura da empresa | Participação opcional, com certificado cadastrado no fluxo automático e etapa manual quando configurada. |
| Acompanhamento | Histórico do envelope e dos signatários, substituição de convite, cancelamento, verificação e acesso ao PDF e às evidências. |

A criação de envelopes e a assinatura direta dispensam tipo de documento e declaração de formalidades. Os registros anteriores preservam suas evidências.

A consulta inicial em BPMN usa o histórico disponível no envelope. A revisão deve verificar a diferença entre um envio aceito pelo provedor e uma entrega confirmada. Cada canal e método acima ainda exige a validação prevista para o lançamento.

### Critérios para liberar uma opção

A primeira entrega só termina quando o fluxo de assinatura estiver completo. A validação do caminho por e-mail é um marco intermediário. Inventarie todos os canais de notificação e métodos de assinatura que aparecem no wizard. Todos fazem parte da entrega, inclusive os que dependem de serviços externos. Configure e teste essas integrações em ambiente de teste. Qualquer opção adiada por decisão explícita deve sair do fluxo publicado.

Cada opção exige uma execução real em ambiente de teste e um teste automatizado de regressão.

A aceitação final exige que o responsável pelo produto percorra pessoalmente todas as etapas do wizard e valide os caminhos de sucesso dos canais e métodos previstos em ambiente de teste. Os testes automatizados são obrigatórios. Cenários de falha podem ser validados apenas por testes automatizados. A entrega permanece em aberto enquanto houver etapas pendentes na validação manual.

| Opção | O que verificar |
| --- | --- |
| Canal de notificação | A mensagem chega pelo canal escolhido, o convite abre e falhas de envio aparecem no histórico. |
| Método de assinatura | O signatário conclui pelo método escolhido. Quando todos os signatários obrigatórios terminam, o PDF final fica disponível e o histórico registra o resultado. |

### Roteiro de aceite manual

O ambiente local usa Mailpit para e-mail. Para testar convites e códigos por WhatsApp, configure a ponte Baileys e informe o UUID da sessão pareada em `APP_ASSINATURAS_WHATSAPP_SESSAO`. Para SMS, configure o gateway com as variáveis de `.env.example`. Para abrir os convites em outro aparelho, use um ambiente de teste com endereço acessível ao aparelho.

1. No Trator Regras de Negócio, abra **+ Assinatura**, salve o rascunho, publique e confira a versão.
2. No Trator de Assinatura, abra **+ Assinatura**. Prepare um PDF e passe por todos os passos do wizard. Use destinatários de teste e confirme a entrega por e-mail, WhatsApp e SMS quando selecionar cada canal.
3. Abra o convite como signatário e conclua os caminhos de sucesso da assinatura na tela, dos códigos por e-mail, WhatsApp e SMS e da selfie. Selecione também os caminhos de assinatura da empresa previstos no wizard.
4. Quando todos terminarem, confira o estado do envelope, o PDF final e as evidências. Abra o BPMN nos detalhes, compare as etapas com o histórico e confira a versão publicada usada pelo envelope.
5. Registre os caminhos aprovados e as pendências. A entrega fecha quando todos os passos tiverem sido validados pelo responsável pelo produto e os testes de regressão estiverem aprovados.

### Cobertura de falhas

Antes de liberar o fluxo, inventarie todos os cenários de falha identificados no código, nas telas e nas integrações de cada etapa. A cobertura inclui preparação e armazenamento do documento, envio e reenvio, abertura do convite, verificação de acesso, assinatura, finalização e entrega do PDF. Inclua entradas inválidas, falta de permissão, expiração, indisponibilidade de serviços, ações repetidas e concorrência onde se aplicarem.

Para cada cenário, registre no plano de testes como reproduzi-lo, o estado esperado do documento, a mensagem para a pessoa afetada, o evento no histórico e a recuperação ou o encerramento esperado. Cubra cada cenário identificado com teste de regressão antes de liberar a etapa. Quando surgir uma falha nova, acrescente o cenário ao inventário e à cobertura.

Uma falha pode ser recuperada no mesmo envelope enquanto o conteúdo a assinar permanecer igual. Se um convite falhar, reenvie apenas o convite pendente e preserve as assinaturas já coletadas. Alterar o conteúdo inicia uma nova coleta para a nova versão e preserva o histórico da versão anterior.

Se o link de um convite expirar, o responsável pode emitir um novo link apenas para o signatário pendente, desde que o envelope esteja aberto e o conteúdo permaneça igual. O histórico registra o reenvio, e as assinaturas já coletadas são preservadas.

Se um signatário obrigatório recusar, encerre o envelope como **Recusado** e invalide os convites pendentes. O responsável pode consultar quem recusou e as assinaturas já coletadas. Para retomar a negociação, pode criar um novo envelope a partir do anterior, mantendo o envelope recusado disponível no histórico.

## Trator Regras de Negócio

O Trator lista processos de negócio e abre seus diagramas BPMN para edição. **+ Assinatura** é a primeira regra cadastrada. O editor compõe fluxos com telas e ações previamente cadastradas na FIRMA. O rascunho inicial de **+ Assinatura** é registrado ao abrir a lista de regras. Ao selecionar uma etapa no editor, a descrição aparece abaixo do diagrama.

O Trator de Assinatura continua sendo o local para criar, consultar e acompanhar envelopes, inclusive os criados antes da existência do Trator Regras de Negócio. O Trator Regras de Negócio é o local para construir, revisar e publicar os diagramas. A publicação de uma regra mantém os envelopes no Trator de Assinatura.

Nos detalhes do envelope, o Trator de Assinatura exibe o BPMN em modo de consulta visual e interativa, junto ao histórico. Ao passar o mouse ou focar uma etapa pelo teclado, a pessoa vê um resumo com estado, responsável, horários e campos úteis para entender o que ocorreu. Ao selecionar a etapa, abre os detalhes completos que tem permissão para consultar. Tokens, códigos de verificação e senhas ficam fora de ambas as visualizações. A interface segue o design do Trator e toma como referência funcional o acompanhamento de processos do [GeneXus GXflow](https://training.genexus.com/en/learning/pdf/first-steps-to-automate-processes-with-genexus#page=41).

Quando uma etapa se repetir por signatário ou por tentativa, mantenha uma única etapa no diagrama com um resumo, como **2 enviados, 1 pendente**. Nos detalhes, mostre os eventos em ordem cronológica com o signatário e a tentativa associados.

- **Salvar rascunho** guarda alterações em edição. **Publicar** coloca uma versão em produção e registra a versão, a data e quem publicou.
- Na primeira fase, o diagrama publicado é a referência para acompanhar o wizard atual. As telas e os serviços atuais continuam executando o fluxo.
- Ao criar um envelope, vincule-o à versão publicada naquele momento. Uma nova publicação vale para os envelopes criados depois. O acompanhamento dos envelopes anteriores mantém a versão de origem.
- O acompanhamento destaca apenas etapas confirmadas pelos eventos existentes. Etapas sem evidência ficam marcadas como **sem registro**. A ausência de um evento fica registrada como lacuna do acompanhamento.
- Vincule cada etapa do diagrama a uma tela, ação ou evento conhecido da FIRMA. Antes de publicar, o editor indica vínculos inválidos. Etapas com vínculo válido e sem evento de histórico podem ser publicadas como **sem registro**.
- Inicialmente, qualquer login do espaço de trabalho pode acessar, editar e publicar. A gestão futura de cargos e funcionários vai determinar as telas e ações disponíveis para cada login.
- Na fase de execução, o motor BPMN coordena tarefas, condições e transições usando as telas e ações cadastradas. Novas instâncias começam na versão publicada. Instâncias em andamento mantêm a versão de origem.

Para aprovar a primeira entrega do Trator, o responsável pelo produto cria e publica um rascunho de **+ Assinatura**, acompanha uma assinatura real em ambiente de teste e compara o diagrama com o histórico do envelope. As etapas confirmadas devem estar destacadas, e as etapas sem evidência devem aparecer como **sem registro**.

Avaliar o [bpmn-js](https://github.com/bpmn-io/bpmn-js) para edição e visualização e o [Flowable](https://github.com/flowable/flowable-engine) para execução em uma fase posterior. A escolha depende da validação da integração e das licenças.

## Relacionamento com o cliente

A FIRMA usa a ponte Baileys para os envios de assinatura por WhatsApp. O pareamento é feito por QR e os envios usam a sessão definida na configuração do ambiente.

## Catálogo de dados

O Mathesar permite inspecionar as tabelas, colunas e chaves estrangeiras do PostgreSQL. No ambiente local, ele usa uma cópia separada da estrutura, sem os registros da aplicação. Veja a [receita local](README.md#mathesar-local).

## Tabela GLOBAL

Cada item de negócio dos sistemas integrados terá um registro próprio na tabela `GLOBAL` e poderá se relacionar com outros registros. Um cliente pode ter vários atendimentos, e cada atendimento pode se vincular aos documentos que gerou. A tabela também deve comportar tipos como paciente e faixa musical. O esquema físico, os campos comuns e os campos específicos de cada tipo ainda estão em aberto.

## Produção musical independente

O primeiro resultado desse fluxo é permitir que um artista prepare e acompanhe o lançamento de uma faixa dentro da FIRMA. A visão inclui distribuição, assinatura vinculada à música, documentação de direitos, acompanhamento de royalties e criação de NFTs. O sentido de assinatura musical, os documentos e o canal de distribuição ainda precisam ser definidos.

Avaliar o [processador DDEX do Audius](https://docs.audius.co/distributors/self-serve/overview/) para ingestão e publicação no Audius e o [stardust-distro](https://github.com/daddykev/stardust-distro) para geração e entrega de pacotes DDEX. A assinatura digital vem primeiro.
