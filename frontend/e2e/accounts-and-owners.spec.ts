import { type Browser, type Page } from "@playwright/test";

import { expect, test } from "./fixtures";

/*
 * Needs Supabase configured (frontend/.env.local + backend/.env) with "Confirm email" turned off,
 * so throwaway accounts can sign in straight away. Skipped otherwise.
 */
const CAFE = "/cafes/demo_00_2374610_9037420";

test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  const config = await (await request.get("http://localhost:8080/api/config")).json();
  test.skip(!config.authConfigured, "Supabase isn't configured: account tests skipped");
});

async function signUp(page: Page) {
  const email = `e2e-${Date.now()}-${Math.random().toString(36).slice(2, 8)}@example.com`;
  const password = `E2e-${crypto.randomUUID()}`;
  await page.goto("/signup");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  await page.getByLabel("Confirm password").fill(password);
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page.getByRole("button", { name: "Account" })).toBeVisible({ timeout: 15_000 });
  return email;
}

async function newUser(browser: Browser) {
  const context = await browser.newContext({ permissions: ["geolocation"], geolocation: { latitude: 23.7461, longitude: 90.3742 } });
  const page = await context.newPage();
  await signUp(page);
  return { context, page };
}

test("a signed-in guest saves a café and finds it under Saved", async ({ browser }) => {
  const { context, page } = await newUser(browser);
  await page.goto(CAFE);
  await page.getByRole("button", { name: "Save café" }).click();
  await expect(page.getByRole("button", { name: "Remove from saved cafés" })).toBeVisible();

  await page.goto("/favorites");
  await expect(page.getByRole("link", { name: "Demo Quiet Pages Café" })).toBeVisible();

  await page.goto(CAFE);
  await page.getByRole("button", { name: "Remove from saved cafés" }).click();
  await page.goto("/favorites");
  await expect(page.getByText("Nothing saved yet")).toBeVisible();
  await context.close();
});

test("signed-out visitors are sent to sign in and back", async ({ page }) => {
  await page.goto("/owner");
  await expect(page).toHaveURL(/\/login\?next=%2Fowner/);
  await page.goto("/favorites");
  await expect(page).toHaveURL(/\/login\?next=%2Ffavorites/);
});

test("a café owner claims a demo café and confirms its facts", async ({ browser }) => {
  const { context, page } = await newUser(browser);

  await page.goto(CAFE);
  await page.getByRole("link", { name: "Claim this café" }).click();
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Demo Quiet Pages Café");
  await page.getByRole("button", { name: "Manager" }).click();
  await page.getByLabel(/Phone number/).fill("+880 1700-000000");
  await page.getByRole("button", { name: "Claim this café" }).click();

  // Demo cafés are approved straight away and open in the facts editor.
  await expect(page).toHaveURL(/\/owner\/cafes\/demo_00_/);
  const save = page.getByRole("button", { name: "Save facts" });
  await expect(save).toBeDisabled();
  await page.getByRole("radiogroup", { name: "Free Wi-Fi for guests" }).getByText("No").click();
  await page.getByRole("radiogroup", { name: "Quiet most of the day" }).getByText("Yes").click();
  await expect(page.getByText("You have unsaved changes.")).toBeVisible();
  await save.click();
  await expect(page.getByText(/Saved\. Guests now see these/)).toBeVisible();

  await page.reload();
  await expect(page.getByRole("radiogroup", { name: "Free Wi-Fi for guests" }).getByRole("radio", { name: "No" })).toBeChecked();

  await page.getByRole("link", { name: "View café page" }).click();
  await expect(page.getByText("Confirmed by the café").first()).toBeVisible();

  await page.goto("/owner");
  await expect(page.getByText("Approved")).toBeVisible();
  await context.close();
});

test("another user can't edit a café they haven't claimed", async ({ browser }) => {
  const { context, page } = await newUser(browser);
  await page.goto("/owner/cafes/ChIJO1Q4uqfHVTcRLteW0krx1ZE");
  await expect(page.getByText("You can't edit this café yet")).toBeVisible();
  await expect(page.getByText("You haven't claimed this café.")).toBeVisible();

  const res = await page.request.get("http://localhost:8080/api/admin/claims");
  expect(res.status()).toBe(401);
  await context.close();
});
