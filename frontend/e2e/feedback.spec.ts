import { expect, test, type Page } from '@playwright/test';
import { mockApi } from './mock-api';

// The "Dar feedback" dialog: opened from the header or the "Sobre" page, sent to POST /api/feedback.

async function openFromHeader(page: Page, mobile: boolean) {
  await page
    .getByRole('banner')
    .getByRole('button', { name: mobile ? 'Feedback' : 'Dar feedback' })
    .click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('heading', { name: 'Dar feedback' })).toBeVisible();
  return dialog;
}

test('sends with a name: Zé thanks by name, and the form starts empty next time', async ({
  page,
}, info) => {
  const api = await mockApi(page);
  await page.goto('/');
  const dialog = await openFromHeader(page, info.project.name === 'mobile');

  const send = dialog.getByRole('button', { name: 'Enviar' });
  await expect(send).toBeDisabled();
  await expect(dialog).toContainText(
    'Guardamos só o que você escrever aqui, sem e-mail nem login.',
  );
  await dialog.getByLabel('Seu nome (opcional)').fill('  Ana  ');
  await expect(send).toBeDisabled(); // the name alone is not enough

  await dialog.getByLabel('Para que você usaria o Mana Bem?').fill('ver se a carta vale no Pauper');
  await dialog.getByLabel('Diga o que quiser').fill('Muito bom!');
  await send.click();

  await expect(
    dialog.getByRole('heading', { name: 'Valeu, Ana! O Zé recebeu seu recado' }),
  ).toBeVisible();
  await expect(dialog).toContainText('Seu nome pode aparecer nos agradecimentos da página Sobre.');
  await expect(dialog.getByRole('button', { name: 'Voltar ao Mana Bem' })).toBeFocused();
  expect(api.feedbacks).toEqual([
    { usage: 'ver se a carta vale no Pauper', message: 'Muito bom!', name: 'Ana' },
  ]);

  await dialog.getByRole('button', { name: 'Voltar ao Mana Bem' }).click();
  await expect(dialog).toBeHidden();
  const again = await openFromHeader(page, info.project.name === 'mobile');
  await expect(again.getByLabel('Diga o que quiser')).toHaveValue('');
  await expect(again.getByLabel('Seu nome (opcional)')).toHaveValue('');
});

test('sends without a name from the "Sobre" page', async ({ page }) => {
  const api = await mockApi(page);
  await page.goto('/sobre');
  await page.getByRole('main').getByRole('button', { name: 'Dar feedback' }).click();

  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('Diga o que quiser').fill('Faltou o filtro por artista');
  await dialog.getByRole('button', { name: 'Enviar' }).click();

  await expect(
    dialog.getByRole('heading', { name: 'Valeu! O Zé recebeu seu recado' }),
  ).toBeVisible();
  await expect(dialog).not.toContainText('Seu nome');
  expect(api.feedbacks).toEqual([{ message: 'Faltou o filtro por artista' }]);
});

test('a failed send keeps what was written, and "Tentar de novo" sends it', async ({
  page,
}, info) => {
  const api = await mockApi(page);
  api.feedbackStatus = 500;
  await page.goto('/');
  const dialog = await openFromHeader(page, info.project.name === 'mobile');

  await dialog.getByLabel('Diga o que quiser').fill('Achei um problema');
  await dialog.getByRole('button', { name: 'Enviar' }).click();
  await expect(dialog.getByRole('alert')).toHaveText(
    'Algo deu errado ao enviar. Tente de novo daqui a pouco.',
  );
  await expect(dialog.getByLabel('Diga o que quiser')).toHaveValue('Achei um problema');

  api.feedbackStatus = 201;
  await dialog.getByRole('button', { name: 'Tentar de novo' }).click();
  await expect(
    dialog.getByRole('heading', { name: 'Valeu! O Zé recebeu seu recado' }),
  ).toBeVisible();
  expect(api.feedbacks).toHaveLength(2);
});

test('too many sends: Zé asks to wait', async ({ page }, info) => {
  const api = await mockApi(page);
  api.feedbackStatus = 429;
  await page.goto('/');
  const dialog = await openFromHeader(page, info.project.name === 'mobile');
  await dialog.getByLabel('Diga o que quiser').fill('oi');
  await dialog.getByRole('button', { name: 'Enviar' }).click();
  await expect(dialog.getByRole('alert')).toContainText('Muitos recados seguidos daqui');
});

test('a slow backend: the form locks and Zé says the server is waking up', async ({
  page,
}, info) => {
  const api = await mockApi(page);
  api.feedbackDelay = 6000;
  await page.goto('/');
  const dialog = await openFromHeader(page, info.project.name === 'mobile');
  await dialog.getByLabel('Diga o que quiser').fill('oi');
  await dialog.getByRole('button', { name: 'Enviar' }).click();

  await expect(dialog.getByRole('button', { name: 'Enviando…' })).toBeDisabled();
  await expect(dialog.getByLabel('Diga o que quiser')).toHaveAttribute('readonly', '');
  await expect(
    dialog.getByText('O Zé está acordando o servidor. Pode levar até um minuto…'),
  ).toBeVisible();
  await expect(dialog.getByRole('heading', { name: 'Valeu! O Zé recebeu seu recado' })).toBeVisible(
    {
      timeout: 10_000,
    },
  );
});

test('closing without sending keeps the draft; focus goes back to the button', async ({
  page,
}, info) => {
  const api = await mockApi(page);
  await page.goto('/');
  const mobile = info.project.name === 'mobile';
  const dialog = await openFromHeader(page, mobile);
  await dialog.getByLabel('Diga o que quiser').fill('rascunho');
  await dialog.getByRole('button', { name: 'Cancelar' }).click();

  await expect(dialog).toBeHidden();
  await expect(
    page.getByRole('banner').getByRole('button', { name: mobile ? 'Feedback' : 'Dar feedback' }),
  ).toBeFocused();
  const again = await openFromHeader(page, mobile);
  await expect(again.getByLabel('Diga o que quiser')).toHaveValue('rascunho');
  expect(api.feedbacks).toEqual([]);
});

test('full screen on phones', async ({ page }, info) => {
  test.skip(info.project.name !== 'mobile', 'phones only');
  await mockApi(page);
  await page.goto('/');
  const dialog = await openFromHeader(page, true);
  const panel = dialog.locator('.feedback');
  const viewport = page.viewportSize();
  // Measured after the entry transition (it scales the panel up)
  await expect.poll(async () => (await panel.boundingBox())?.width).toBe(viewport?.width);
  expect((await panel.boundingBox())?.height).toBeGreaterThanOrEqual((viewport?.height ?? 0) - 1);
});
