import { expect, failOnConsoleErrors, test } from "./fixtures";

test.describe("Edge cases and errors", () => {
  test("unknown café shows a friendly not-found state", async ({ page }) => {
    await page.goto("/cafes/demo_99_does_not_exist");
    await expect(page.getByText("We couldn't find that café")).toBeVisible();
    await expect(page.getByRole("link", { name: "See cafés nearby" })).toBeVisible();
  });

  test("malformed café id is treated as not found, not as a server error", async ({ page }) => {
    await page.goto("/cafes/x");
    await expect(page.getByText("We couldn't find that café")).toBeVisible();
  });

  test("unknown page shows the 404 page", async ({ page }) => {
    const res = await page.goto("/no-such-page");
    expect(res?.status()).toBe(404);
    await expect(page).toHaveTitle("Page not found · CafeMatch");
    await expect(page.getByRole("heading", { level: 1 })).toContainText("empty");
  });

  test("a stale results link without saved results opens the form", async ({ page }) => {
    const noErrors = failOnConsoleErrors(page);
    await page.goto("/match?view=results");
    await expect(page.getByRole("heading", { name: /What kind of café/ })).toBeVisible();
    await expect(page).toHaveURL(/\/match$/);
    noErrors();
  });

  test("backend failure during a search shows a recoverable error", async ({ page }) => {
    await page.route("**/api/recommendations", (route) =>
      route.fulfill({ status: 502, contentType: "application/problem+json", body: '{"detail":"A data provider is unavailable right now. Please try again."}' }),
    );
    await page.goto("/match");
    await page.getByRole("button", { name: "Find my café" }).click();
    await expect(page.getByRole("heading", { name: "We couldn't brew your matches." })).toBeVisible({ timeout: 15_000 });
    await expect(page.getByText("A data provider is unavailable right now.")).toBeVisible();
    await page.unroute("**/api/recommendations");
    await page.getByRole("button", { name: "Try again" }).click();
    await expect(page.getByRole("heading", { level: 1 })).toContainText(/fit/, { timeout: 15_000 });
  });

  test("rate-limit response is shown in plain words", async ({ page }) => {
    await page.route("**/api/cafes/nearby**", (route) =>
      route.fulfill({ status: 429, contentType: "application/problem+json", body: '{"detail":"You\'re searching faster than we can brew. Please wait a minute and try again."}' }),
    );
    await page.goto("/discover");
    await expect(page.getByText("Couldn't load cafés")).toBeVisible({ timeout: 15_000 });
    await expect(page.getByText(/searching faster than we can brew/)).toBeVisible();
  });

  test("user text is rendered as text, never as HTML", async ({ page }) => {
    let alerted = false;
    page.on("dialog", (d) => {
      alerted = true;
      void d.dismiss();
    });
    await page.goto("/match");
    await page.getByLabel("Describe the café you want").fill('<img src=x onerror="alert(1)"> quiet cafe');
    await page.getByRole("button", { name: "Find my café" }).click();
    await expect(page.getByRole("heading", { level: 1 })).toContainText(/fit|Nothing/, { timeout: 20_000 });
    expect(alerted).toBe(false);
  });

  test("page titles and link previews are set", async ({ page }) => {
    await page.goto("/discover");
    await expect(page).toHaveTitle("Cafés nearby · CafeMatch");
    await page.goto("/");
    await expect(page.locator('meta[property="og:image"]')).toHaveAttribute("content", /opengraph-image/);
    const og = await page.request.get("/opengraph-image");
    expect(og.status()).toBe(200);
    expect(og.headers()["content-type"]).toBe("image/png");
  });
});

test("landing headline is in the server HTML (visible without JavaScript)", async ({ browser }) => {
  const context = await browser.newContext({ javaScriptEnabled: false });
  const page = await context.newPage();
  await page.goto("/");
  await expect(page.getByRole("heading", { level: 1 })).toContainText("Not the best café.");
  await context.close();
});
