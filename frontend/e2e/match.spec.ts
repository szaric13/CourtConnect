import { expect, test, type Browser, type Page } from '@playwright/test';

const suffix = Date.now().toString(36);

async function signUp(browser: Browser, name: string): Promise<Page> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto('/register');
  await page.getByLabel('Username').fill(name);
  await page.getByLabel('Email').fill(`${name}@example.com`);
  await page.getByLabel('Password').fill('correct-horse-1');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: 'Matches' })).toBeVisible();
  return page;
}

test('two players fill a lobby, chat, play and see their statistics', async ({ browser }) => {
  const ana = `ana_${suffix}`;
  const luka = `luka_${suffix}`;
  const anaPage = await signUp(browser, ana);
  const lukaPage = await signUp(browser, luka);
  anaPage.on('dialog', (dialog) => dialog.accept());

  await anaPage.getByRole('link', { name: 'Create match' }).click();
  await anaPage.getByLabel('Court', { exact: true }).fill('Kalemegdan');
  await anaPage.getByLabel('Players').fill('2');
  await anaPage.getByRole('button', { name: 'Create match' }).click();
  await expect(anaPage.getByRole('heading', { name: 'Kalemegdan' })).toBeVisible();
  await expect(anaPage).toHaveTitle('Kalemegdan | CourtConnect');

  // Luka joins; Ana sees it without reloading
  await lukaPage.goto(new URL(anaPage.url()).pathname);
  await lukaPage.getByRole('button', { name: 'Join match' }).click();
  await expect(anaPage.getByText(`${luka} joined the match`)).toBeVisible();

  await lukaPage.getByLabel('Message', { exact: true }).fill('ajde switch');
  await lukaPage.getByRole('button', { name: 'Send' }).click();
  await expect(anaPage.getByLabel('Messages').getByText('ajde switch')).toBeVisible();

  await anaPage.getByRole('button', { name: 'Team A' }).click();
  await lukaPage.getByRole('button', { name: 'Team B' }).click();
  await anaPage.getByRole('button', { name: "I'm ready" }).click();
  await lukaPage.getByRole('button', { name: "I'm ready" }).click();
  await expect(anaPage.getByText('Live', { exact: true })).toBeVisible();

  // Only the creator keeps the score, and both screens follow it
  await expect(lukaPage.getByRole('button', { name: `${luka} plus 3` })).toHaveCount(0);
  await anaPage.getByRole('button', { name: `${ana} plus 3` }).click();
  await expect(lukaPage.getByTestId('score')).toHaveText('3 : 0');
  await anaPage.getByRole('button', { name: `${luka} plus 2` }).click();
  await expect(lukaPage.getByTestId('score')).toHaveText('3 : 2');
  await expect(lukaPage).toHaveTitle('3 : 2 Kalemegdan | CourtConnect');
  await anaPage.getByRole('button', { name: 'Undo last basket' }).click();
  await expect(lukaPage.getByTestId('score')).toHaveText('3 : 0');

  // The keyboard stays on the same button, so the next basket needs only another Enter
  const onePoint = anaPage.getByRole('button', { name: `${luka} plus 1` });
  await onePoint.press('Enter');
  await expect(anaPage.getByTestId('score')).toHaveText('3 : 1');
  await expect(onePoint).toBeFocused();
  await anaPage.keyboard.down('Enter');
  await expect(anaPage.getByTestId('score')).toHaveText('3 : 2');
  await anaPage.keyboard.down('Enter'); // the same key, still held
  await anaPage.keyboard.up('Enter');
  await anaPage.getByRole('button', { name: 'Undo last basket' }).click();
  await expect(anaPage.getByTestId('score')).toHaveText('3 : 1');
  await anaPage.getByRole('button', { name: 'Undo last basket' }).click();
  await expect(lukaPage.getByTestId('score')).toHaveText('3 : 0');

  // A dropped connection catches up on its own
  await lukaPage.context().setOffline(true);
  await anaPage.getByRole('button', { name: `${ana} plus 1` }).click();
  await expect(anaPage.getByTestId('score')).toHaveText('4 : 0');
  await lukaPage.context().setOffline(false);
  await lukaPage.reload();
  await expect(lukaPage.getByTestId('score')).toHaveText('4 : 0');

  await anaPage.getByRole('button', { name: 'Finish match' }).click();
  await expect(lukaPage.getByText('Finished', { exact: true })).toBeVisible();

  await lukaPage.goto('/ranking');
  await expect(lukaPage).toHaveTitle('Ranking | CourtConnect');
  await expect(lukaPage.getByRole('row').filter({ hasText: ana })).toContainText('1-0-0');
  await expect(lukaPage.getByRole('row').filter({ hasText: luka })).toContainText('0-0-1');

  // The match stays in both players' history
  await lukaPage.goto(`/players/${ana}`);
  await expect(lukaPage.getByRole('link', { name: /Kalemegdan/ })).toContainText('4 : 0');
  await lukaPage.getByRole('link', { name: 'Matches', exact: true }).click();
  await lukaPage.getByRole('button', { name: 'My matches' }).click();
  await expect(lukaPage.getByRole('link', { name: /Kalemegdan/ })).toHaveCount(1);
});

test('shows why sign-in and registration fail', async ({ page }) => {
  await page.goto('/');
  await page.getByLabel('Username').fill(`nobody_${suffix}`);
  await page.getByLabel('Password').fill('wrong-password');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('alert')).toHaveText('Invalid username or password');

  await page.getByRole('link', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: 'Create account' })).toBeVisible();
  await page.getByLabel('Username').fill('a!');
  await page.getByLabel('Email').fill('ana@example.com');
  await page.getByLabel('Password').fill('correct-horse-1');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByText('must be 3-30 letters, digits or underscores')).toBeVisible();

  // Focus and the reason reach people who use a keyboard or a screen reader
  const username = page.getByRole('textbox', { name: 'Username', exact: true });
  await expect(username).toBeFocused();
  await expect(username).toHaveAttribute('aria-invalid', 'true');
  await expect(username).toHaveAccessibleDescription('must be 3-30 letters, digits or underscores');
});

test('finds matches by court', async ({ browser }) => {
  const page = await signUp(browser, `mila_${suffix}`);
  for (const court of [`Ada ${suffix}`, `Tašmajdan ${suffix}`]) {
    await page.goto('/matches/new');
    await page.getByLabel('Court', { exact: true }).fill(court);
    await page.getByRole('button', { name: 'Create match' }).click();
    await expect(page.getByRole('heading', { name: court })).toBeVisible();
  }

  await page.goto('/');
  const search = page.getByLabel('Search by court');
  await search.fill(`tašmajdan ${suffix}`);
  await expect(page.getByRole('heading', { name: `Tašmajdan ${suffix}` })).toBeVisible();
  await expect(page.getByRole('heading', { name: `Ada ${suffix}` })).toHaveCount(0);

  await page.getByRole('button', { name: 'Live now' }).click();
  await expect(page.getByText(`No matches at “tašmajdan ${suffix}”`)).toBeVisible();
  await page.goBack();
  await expect(page.getByRole('heading', { name: `Tašmajdan ${suffix}` })).toBeVisible();
  await expect(search).toHaveValue(`tašmajdan ${suffix}`);
});

test('recovers when loading fails', async ({ browser }) => {
  const page = await signUp(browser, `iva_${suffix}`);
  const court = `Banjica ${suffix}`;
  await page.goto('/matches/new');
  await page.getByLabel('Court', { exact: true }).fill(court);
  await page.getByRole('button', { name: 'Create match' }).click();
  await expect(page.getByRole('heading', { name: court })).toBeVisible();
  const matchUrl = page.url();
  const retry = page.getByRole('button', { name: 'Try again' });

  // Results of the previous filter must not look like results of the new one
  await page.goto(`/?court=${encodeURIComponent(court)}`);
  await expect(page.getByRole('heading', { name: court })).toBeVisible();
  await page.route('**/api/matches**', (route) => route.abort());
  await page.getByRole('button', { name: 'My matches' }).click();
  await expect(page.getByRole('alert')).toContainText('Cannot reach the server');
  await expect(page.getByRole('heading', { name: court })).toHaveCount(0);
  await page.unroute('**/api/matches**');
  await retry.click();
  await expect(page.getByRole('heading', { name: court })).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);

  // Without live updates, which would load the match again as soon as they connect
  await page.routeWebSocket('**/ws/**', () => {});
  await page.route('**/api/matches/**', (route) => route.abort());
  await page.goto(matchUrl);
  await expect(page.getByRole('alert')).toContainText('Cannot reach the server');
  await page.unroute('**/api/matches/**');
  await retry.click();
  await expect(page.getByRole('heading', { name: court })).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);
});

test('explains addresses that lead nowhere', async ({ browser }) => {
  const page = await signUp(browser, `sara_${suffix}`);
  let connections = 0;
  page.on('websocket', () => connections++);

  await page.goto('/matches/abc');
  await expect(page.getByRole('heading', { name: 'Match not found' })).toBeVisible();
  await expect(page).toHaveTitle('Match not found | CourtConnect');
  await page.waitForTimeout(3000); // longer than the pause before a reconnect
  const lost = connections;
  await page.waitForTimeout(3000);
  expect(connections, 'keeps reconnecting').toBe(lost);

  await page.goto('/matches/999999999');
  await expect(page.getByRole('heading', { name: 'Match not found' })).toBeVisible();
  await page.goto(`/players/nobody_${suffix}`);
  await expect(page.getByRole('heading', { name: 'Player not found' })).toBeVisible();
  await page.getByRole('link', { name: 'See all matches' }).click();
  await expect(page.getByRole('heading', { name: 'Matches', exact: true })).toBeVisible();
});

test('going back returns to the same page of the ranking', async ({ browser }) => {
  const name = `nina_${suffix}`;
  const page = await signUp(browser, name);
  // Three pages would need dozens of finished matches, so the server's answer is made up
  await page.route('**/api/users/ranking?*', (route) => {
    const number = Number(new URL(route.request().url()).searchParams.get('page'));
    const player = {
      username: name, position: null, heightCm: null, rating: 5, gamesPlayed: 1, wins: 1, draws: 0, losses: 0, totalPoints: 3,
    };
    return route.fulfill({
      json: { content: [{ rank: number * 20 + 1, player }], page: number, size: 20, totalElements: 41, totalPages: 3 },
    });
  });

  await page.getByRole('link', { name: 'Ranking' }).click();
  await page.getByRole('button', { name: 'Next' }).click();
  await expect(page.getByText('Page 2 of 3')).toBeVisible();
  await page.getByRole('link', { name }).click();
  await expect(page.getByRole('heading', { name })).toBeVisible();
  await page.goBack();
  await expect(page.getByText('Page 2 of 3')).toBeVisible();
});

test('an open list picks up new matches and players', async ({ browser }) => {
  const court = `Zvezdara ${suffix}`;
  const context = await browser.newContext();
  const watching = await context.newPage();
  await watching.clock.install();
  const creating = await signUp(browser, `vuk_${suffix}`);
  await watching.goto('/register');
  await watching.getByLabel('Username').fill(`tara_${suffix}`);
  await watching.getByLabel('Email').fill(`tara_${suffix}@example.com`);
  await watching.getByLabel('Password').fill('correct-horse-1');
  await watching.getByRole('button', { name: 'Create account' }).click();
  await watching.getByLabel('Search by court').fill(court);
  await watching.clock.runFor(1000);
  await expect(watching.getByText(`No matches at “${court}”`)).toBeVisible();

  await creating.goto('/matches/new');
  await creating.getByLabel('Court', { exact: true }).fill(court);
  await creating.getByRole('button', { name: 'Create match' }).click();
  await expect(creating.getByRole('heading', { name: court })).toBeVisible();

  const online = watching.waitForResponse('**/api/users/online');
  await watching.clock.runFor(30_000);
  await online;
  await expect(watching.getByRole('heading', { name: court })).toBeVisible();
});
