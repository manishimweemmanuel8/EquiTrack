import { test, expect } from '@playwright/test';

const EMAIL = process.env.E2E_EMAIL || 'admin@acme.test';
const PASSWORD = process.env.E2E_PASSWORD || 'password';

test('local login lands on landing/dashboard', async ({ page }) => {
  await page.goto('/login');
  await page.getByLabel(/email/i).fill(EMAIL);
  await page.getByLabel(/password/i).fill(PASSWORD);
  await page.getByRole('button', { name: /sign in|log in/i }).click();
  await expect(page).toHaveURL(/\/(assets|org|$)/, { timeout: 10_000 });
});

test('SSO redirect bounces to Keycloak', async ({ page }) => {
  await page.goto('/login');
  const ssoBtn = page.getByRole('button', { name: /sso|sign in with sso/i });
  // Skip if SSO button hasn't been wired into the login UI yet (follow-up A1).
  if ((await ssoBtn.count()) === 0) test.skip();
  await ssoBtn.click();
  await expect(page).toHaveURL(/keycloak|realms\/equitrack/i, { timeout: 10_000 });
});
