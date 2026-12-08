const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const endereco = readFileSync(0, 'utf8').trim();
const origem = new URL(endereco).origin;

(async () => {
  const navegador = await chromium.launch({ executablePath: process.env.CHROME_BIN || '/usr/bin/google-chrome', headless: true, args: ['--no-sandbox'] });
  try {
    const pagina = await navegador.newPage();
    await pagina.route(url => url.origin !== origem, rota => rota.abort());
    const cdp = await pagina.context().newCDPSession(pagina);
    await cdp.send('WebAuthn.enable');
    await cdp.send('WebAuthn.addVirtualAuthenticator', { options: {
      protocol: 'ctap2', transport: 'internal', hasResidentKey: true, hasUserVerification: true,
      isUserVerified: true, automaticPresenceSimulation: true
    } });
    await pagina.goto(endereco, { waitUntil: 'domcontentloaded' });
    const cadastrar = pagina.getByRole('button', { name: 'Cadastrar passkey' });
    const resposta = pagina.waitForResponse(r => new URL(r.url()).pathname === '/api/passkey/cadastro');
    await cadastrar.click();
    const resultado = await resposta;
    assert.equal(resultado.status(), 204);
    await pagina.getByLabel('Mensagens daFIRMA').getByText('Passkey cadastrada.').waitFor();
    await pagina.goto('about:blank');
    await pagina.goto(endereco, { waitUntil: 'domcontentloaded' });
    await cadastrar.click();
    await pagina.getByLabel('Mensagens daFIRMA').getByText('Convite inválido ou vencido. Solicite um novo cadastro.').waitFor();
    const base = new URL(endereco).origin;
    await pagina.goto(base + '/entrar', { waitUntil: 'domcontentloaded' });
    async function entrar() {
      const chegada = pagina.waitForResponse(r => new URL(r.url()).pathname === '/api/passkey/login');
      await pagina.getByRole('button', { name: 'ENTRAR', exact: true }).click();
      const resultado = await chegada;
      assert.equal(resultado.status(), 204);
    }
    await entrar();
    const sessao = await pagina.evaluate(async () => (await fetch('/api/passkey/sessao')).json());
    assert.ok(sessao.expiraEm > Date.now() + 86390000);
    assert.ok(sessao.expiraEm <= Date.now() + 86400000);
    const cookies = await pagina.context().cookies();
    const cookie = cookies.find(c => c.name === 'afirma_passkey');
    assert.ok(cookie.httpOnly);
    assert.equal(cookie.sameSite, 'Strict');
    assert.equal(await pagina.evaluate(async () => (await fetch('/api/passkey/sair', { method: 'POST' })).status), 204);
    assert.equal(await pagina.evaluate(async () => (await fetch('/api/passkey/sessao')).status), 401);
    console.log('Cadastro, convite de uso único, login, prazo de 24 horas e logout passaram.');
  } finally { await navegador.close(); }
})().catch(erro => { console.error(erro); process.exitCode = 1; });
