const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const endereco = readFileSync(0, 'utf8').trim();
const origem = new URL(endereco).origin;

(async () => {
  const navegador = await chromium.launch({ executablePath: process.env.CHROME_BIN || '/usr/bin/google-chrome', headless: true, args: ['--no-sandbox'] });
  try {
    const pagina = await navegador.newPage();
    pagina.setDefaultTimeout(12000);
    const errosPaginas = [];
    pagina.on('pageerror', erro => errosPaginas.push({
      rota: new URL(pagina.url()).pathname,
      erro: erro.message,
    }));
    await pagina.route(url => url.origin !== origem, rota => rota.abort());
    const cdp = await pagina.context().newCDPSession(pagina);
    await cdp.send('WebAuthn.enable');
    await cdp.send('WebAuthn.addVirtualAuthenticator', { options: {
      protocol: 'ctap2', transport: 'internal', hasResidentKey: true, hasUserVerification: true,
      isUserVerified: true, automaticPresenceSimulation: true
    } });
    const resposta = pagina.waitForResponse(r => new URL(r.url()).pathname === '/api/passkey/cadastro');
    await pagina.goto(endereco, { waitUntil: 'domcontentloaded' });
    assert.equal((await resposta).status(), 204);
    assert.equal(pagina.url(), origem + '/entrar');
    await pagina.getByText('Passkey cadastrada.', { exact: true }).waitFor();
    await pagina.goto('about:blank');
    await pagina.goto(endereco, { waitUntil: 'domcontentloaded' });
    await pagina.getByText('Convite inválido ou vencido. Solicite um novo cadastro.', { exact: true }).waitFor();
    const base = new URL(endereco).origin;
    await pagina.goto(base + '/', { waitUntil: 'domcontentloaded' });
    await pagina.getByRole('link', { name: 'ENTRAR', exact: true }).click();
    await pagina.waitForURL(base + '/entrar');
    async function entrar() {
      const chegada = pagina.waitForResponse(r => new URL(r.url()).pathname === '/api/passkey/login');
      await pagina.getByRole('button', { name: 'ENTRAR', exact: true }).click();
      const resultado = await chegada;
      assert.equal(resultado.status(), 204);
    }
    const listas = ['/api/envelopes/documentos', '/api/assineai/assinaturas'].map(rota =>
      pagina.waitForResponse(resposta => new URL(resposta.url()).pathname === rota && resposta.ok()));
    await entrar();
    await pagina.waitForURL(base + '/afirma/trator');
    await Promise.all(listas);
    assert.equal(await pagina.locator('.rodape-fixo-trator, #lista-token, #lista-chave, #lista-conectar').count(), 0);
    const comandos = pagina.locator('.lista-toolbar .toolbar-grupo');
    assert.equal(await pagina.locator('#fonte-assinaturas').count(), 0);
    const sessao = await pagina.evaluate(async () => (await fetch('/api/passkey/sessao')).json());
    assert.ok(sessao.expiraEm > Date.now() + 86390000);
    assert.ok(sessao.expiraEm <= Date.now() + 86400000);
    const cookies = await pagina.context().cookies();
    const cookie = cookies.find(c => c.name === 'afirma_passkey');
    assert.ok(cookie.httpOnly);
    assert.equal(cookie.sameSite, 'Strict');
    for (const rota of ['/afirma/regras-de-negocio', '/preparar-assinaturas', '/empresa', '/chat', '/talkative/trator', '/assinatura', '/advai', '/assineai/modelos-email', '/assineai/inventor', '/assineai/inventor/configuracao', '/assineai/pagina-assinatura']) {
      const tela = await pagina.goto(base + rota, { waitUntil: 'domcontentloaded' });
      assert.equal(tela.status(), 200, rota);
      await pagina.waitForLoadState('load');
      assert.equal(await pagina.locator('#lista-token, #lista-chave, #lista-conectar, #empresa-token').count(), 0, rota);
    }
    await pagina.goto(base + '/afirma/trator', {waitUntil: 'domcontentloaded'});
    for (const rota of ['/api/envelopes/documentos', '/api/assineai/recursos', '/api/regras-negocio']) {
      assert.equal(await pagina.evaluate(async rota => (await fetch(rota)).status, rota), 200, rota);
    }
    const origemInvalida = await pagina.request.post(base + '/api/assineai/empresa/certificado',
      { headers: { Origin: 'https://outro.example.test', Cookie: cookie.name + '=' + cookie.value } });
    assert.equal(origemInvalida.status(), 403);
    await comandos.getByRole('button', { name: 'Sair', exact: true }).click();
    await pagina.waitForURL(base + '/entrar');
    await pagina.goto(base + '/preparar-assinaturas', { waitUntil: 'domcontentloaded' });
    await pagina.waitForURL(base + '/entrar');
    await pagina.goto(base + '/convite/convite-de-teste', { waitUntil: 'domcontentloaded' });
    assert.ok(pagina.url().includes('/convite/'));
    assert.deepEqual(errosPaginas, []);
    console.log('Entrada por passkey, navegação sem rodapé de credenciais, proteção de origem e saída passaram.');
  } finally { await navegador.close(); }
})().catch(erro => { console.error(erro); process.exitCode = 1; });
