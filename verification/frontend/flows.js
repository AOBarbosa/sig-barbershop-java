// Validation of the original frontend flows against the Java API (issue #52).
//
// Needs: the Java API on API_URL (default http://localhost:8000) started FRESH (in-memory seed or a
// MySQL volume recreated with "docker compose down -v"), the original frontend on FRONT_URL
// (default http://localhost:3000) built with NEXT_PUBLIC_API_URL pointing to the API, and
// Playwright (see docs/frontend/VALIDACAO.md).
//
//   node verification/frontend/flows.js [screenshot-folder]
//
// Exit: 0 every flow passed, 1 some flow failed. The flows write data, so run them once per fresh
// start of the API (the ids 5 and 7 below are the first sale and appointment created after the seed).
const { chromium } = require('playwright');
const FRONT = process.env.FRONT_URL || 'http://localhost:3000';
const API = process.env.API_URL || 'http://localhost:8000';
const shots = process.argv[2] || 'docs/frontend/img';
const results = [];


async function login(page, email, senha) {
  await page.goto(FRONT + '/login');
  await page.fill("input[name='email']", email);
  await page.fill("input[name='senha']", senha);
  await page.click("button:has-text('Entrar')");
  await page.waitForLoadState('networkidle');
}

async function flow(browser, name, fn) {
  const ctx = await browser.newContext({ viewport: { width: 1280, height: 900 } });
  const page = await ctx.newPage();
  const apiErrors = [];
  page.on('response', r => {
    if (r.url().startsWith(API) && r.status() >= 400 && !r.url().endsWith('/auth/me')) {
      apiErrors.push(`${r.request().method()} ${r.url().replace(API, '')} ${r.status()}`);
    }
  });
  const t0 = Date.now();
  try {
    await fn(page);
    results.push({ name, ok: true, ms: Date.now() - t0, apiErrors });
  } catch (e) {
    results.push({ name, ok: false, ms: Date.now() - t0, apiErrors, error: e.message.split('\n')[0] });
  }
  await page.screenshot({ path: `${shots}/fluxo-${name.split(".")[0]}.png`, fullPage: true });
  await ctx.close();
}

const visible = (page, text) => page.getByText(text, { exact: false }).first().waitFor({ timeout: 8000 });

(async () => {
  const browser = await chromium.launch();

  await flow(browser, '0. Todas as telas abrem sem erro de contrato (admin, funcionario)', async page => {
    const pages = ['/app', '/atendimentos', '/atendimentos/1', '/atendimentos/novo', '/barbeiros', '/barbeiros/novo',
      '/barbeiros/6/editar', '/clientes', '/clientes/novo', '/clientes/1/editar', '/clientes/1/pontos', '/fidelidade',
      '/fidelidade/nova', '/fidelidade/1/editar', '/produtos', '/produtos/novo', '/produtos/1/editar', '/servicos',
      '/servicos/novo', '/servicos/1/editar', '/vendas', '/vendas/1', '/vendas/novo'];
    for (const [email, senha] of [['roberto@email.com', 'admin123'], ['marcos@email.com', 'func123']]) {
      await page.context().clearCookies();
      await login(page, email, senha);
      for (const p of pages) {
        await page.goto(FRONT + p);
        await page.waitForLoadState('networkidle');
        const text = await page.locator('body').innerText();
        const bad = text.split('\n').filter(l => /Resposta inválida|Erro ao|Não foi possível/i.test(l));
        if (bad.length) throw new Error(`${email} ${p}: ${bad.join(' | ')}`);
      }
    }
  });

  await flow(browser, '1. Login nos 3 papeis e /auth/me', async page => {
    for (const [email, senha, nome] of [['roberto@email.com', 'admin123', 'Roberto Alves'],
      ['marcos@email.com', 'func123', 'Marcos Oliveira'], ['carlos@email.com', 'cliente123', 'Carlos Mendes']]) {
      await login(page, email, senha);
      await visible(page, nome);
      await page.context().clearCookies();
    }
    await login(page, 'carlos@email.com', 'errada');
    await visible(page, 'Email ou senha invalidos');
  });

  await flow(browser, '2. Agendamento publico (escolhe horario sem login, confirma depois do login)', async page => {
    await page.goto(FRONT + '/');
    await visible(page, 'Agendar horário');
    await page.getByText('Corte simples', { exact: true }).first().click();
    await page.getByText('Fernanda Nunes', { exact: false }).first().click();
    await page.waitForLoadState('networkidle');
    const slot = page.locator('button', { hasText: /\d{2}\/\d{2}\/\d{4} \d{2}:\d{2}/ }).first();
    await slot.waitFor({ timeout: 8000 });
    const label = (await slot.innerText()).trim();
    await slot.click();
    await visible(page, 'Revisar agendamento');
    await page.getByRole('button', { name: 'Confirmar agendamento' }).click();
    await page.waitForURL(/\/login/, { timeout: 8000 });
    await page.fill("input[name='email']", 'carlos@email.com');
    await page.fill("input[name='senha']", 'cliente123');
    await page.click("button:has-text('Entrar')");
    await page.waitForLoadState('networkidle');
    await visible(page, 'Revisar agendamento');
    const sel = page.getByText('Corte simples', { exact: true }).first();
    if (await page.getByRole('button', { name: 'Confirmar agendamento' }).isDisabled()) await sel.click();
    await page.getByRole('button', { name: 'Confirmar agendamento' }).click();
    await visible(page, 'Agendamento confirmado');
    results.slot = label;
  });

  await flow(browser, '3. CRUD de servico (criar, editar, aparece na lista)', async page => {
    await login(page, 'marcos@email.com', 'func123');
    await page.goto(FRONT + '/servicos/novo');
    await page.fill("input[name='nome']", 'Sobrancelha');
    await page.fill("input[name='preco']", '25');
    await page.fill("input[name='duracao_em_minutos']", '20');
    await page.fill("input[name='pontos_gerados']", '2');
    await page.getByText('Salvar serviço').click();
    await page.waitForURL(/\/servicos(\?|$)/, { timeout: 8000 });
    await visible(page, 'Sobrancelha');
    await page.goto(FRONT + '/servicos/1/editar');
    await page.waitForLoadState('networkidle');
    await page.fill("input[name='preco']", '27');
    await page.getByText('Salvar serviço').click();
    await page.waitForURL(/\/servicos(\?|$)/, { timeout: 8000 });
    await visible(page, '27,00');
  });

  await flow(browser, '4. CRUD de produto (admin ve preco de custo)', async page => {
    await login(page, 'roberto@email.com', 'admin123');
    await page.goto(FRONT + '/produtos/novo');
    await page.waitForLoadState('networkidle');
    await page.fill("input[name='nome']", 'Gel fixador');
    await page.fill("input[name='preco_venda']", '22');
    await page.fill("input[name='preco_custo']", '9');
    await page.getByRole('button', { name: /Salvar/ }).click();
    await page.waitForURL(/\/produtos(\?|$)/, { timeout: 8000 });
    await visible(page, 'Gel fixador');
  });

  await flow(browser, '5. Venda: criar com produto, ver detalhe, concluir (pontos)', async page => {
    await login(page, 'marcos@email.com', 'func123');
    await page.goto(FRONT + '/vendas/novo');
    await page.waitForLoadState('networkidle');
    await page.selectOption("select[name='CLIENTE_PESSOA_id_pessoa']", { label: 'Ana Lima' });
    await page.selectOption("select[name='CAIXA_PESSOA_id_pessoa']", { label: 'Roberto Alves' });
    await page.fill("input[name='data_hora']", '2026-12-06T15:00');
    await page.selectOption("select[name='forma_pagamento']", { label: 'Pix' });
    await page.fill("input[aria-label='Quantidade de Pomada modeladora']", '2');
    await page.getByText('Salvar venda').click();
    await page.waitForURL(/\/vendas(\/\d+)?(\?|$)/, { timeout: 8000 });
    await page.waitForLoadState('networkidle');
    await page.goto(FRONT + '/vendas/5');
    await page.waitForLoadState('networkidle');
    await visible(page, 'Pomada modeladora');
    await visible(page, '70,00');
    await page.getByRole('button', { name: 'Concluir' }).click();
    await visible(page, 'Concluída');
  });

  await flow(browser, '6. Atendimento: novo pelo painel, iniciar e concluir', async page => {
    await login(page, 'marcos@email.com', 'func123');
    await page.goto(FRONT + '/atendimentos/novo');
    await page.waitForLoadState('networkidle');
    await page.selectOption("select[name='CLIENTE_PESSOA_id_pessoa']", { label: 'Pedro Souza' });
    await page.selectOption("select[name='BARBEIRO_PESSOA_id_pessoa']", { label: 'Beatriz Santos' });
    await page.waitForLoadState('networkidle');
    const options = await page.locator("select[name='data_hora_inicio'] option").allInnerTexts();
    const slot = options.find(o => /\d{2}\/\d{2}\/\d{4}/.test(o));
    if (!slot) throw new Error('no free slot offered: ' + options.join(','));
    await page.selectOption("select[name='data_hora_inicio']", { label: slot });
    await page.getByText('Barba', { exact: true }).first().click();
    await page.getByText('Salvar atendimento').click();
    await page.waitForURL(/\/atendimentos(\/\d+)?(\?|$)/, { timeout: 8000 });
    await page.goto(FRONT + '/atendimentos/7');
    await page.waitForLoadState('networkidle');
    await visible(page, 'Barba');
    await page.getByRole('button', { name: 'Iniciar' }).click();
    await page.waitForLoadState('networkidle');
    await page.getByRole('button', { name: /Concluir/ }).click();
    await visible(page, 'Concluído');
  });

  await flow(browser, '7. Pontos do cliente (saldo e extrato)', async page => {
    await login(page, 'marcos@email.com', 'func123');
    await page.goto(FRONT + '/clientes/2/pontos');
    await page.waitForLoadState('networkidle');
    await visible(page, 'Venda #2');
  });

  await flow(browser, '8. Regra de fidelidade (criar para servico)', async page => {
    await login(page, 'marcos@email.com', 'func123');
    await page.goto(FRONT + '/fidelidade/nova');
    await page.waitForLoadState('networkidle');
    await page.selectOption('select#servico', { label: 'Hidratacao' });
    await page.fill("input[name='pontos']", '12');
    await page.getByText('Salvar regra').click();
    await page.waitForURL(/\/fidelidade(\?|$)/, { timeout: 8000 });
    await visible(page, 'Hidratacao');
  });

  await browser.close();
  for (const r of results) {
    console.log(`${r.ok ? 'PASS' : 'FAIL'}  ${r.name}  (${(r.ms / 1000).toFixed(1)} s)${r.error ? '\n      ' + r.error : ''}`
      + (r.apiErrors.length ? '\n      API >= 400: ' + r.apiErrors.join(', ') : ''));
  }
  if (results.slot) console.log('booked slot: ' + results.slot);
  process.exit(results.every(r => r.ok) ? 0 : 1);
})();
