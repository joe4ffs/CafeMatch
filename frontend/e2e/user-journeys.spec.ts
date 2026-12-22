import { DHANMONDI, expect, failOnConsoleErrors, test } from "./fixtures";

test.describe("A guest looking for a café", () => {
  test("landing page explains the product and leads to matching", async ({ page }) => {
    const noErrors = failOnConsoleErrors(page);
    await page.goto("/");
    await expect(page).toHaveTitle(/CafeMatch/);
    await expect(page.getByRole("heading", { level: 1 })).toContainText("Not the best café.");
    await expect(page.getByRole("note")).toContainText("Demo");
    await page.getByRole("link", { name: "Find my café" }).first().click();
    await expect(page).toHaveURL(/\/match$/);
    await expect(page.getByRole("heading", { name: /What kind of café/ })).toBeVisible();
    noErrors();
  });

  test("study request: preferences in, explained matches out, café page and back", async ({ page }) => {
    const noErrors = failOnConsoleErrors(page);
    await page.goto("/match");
    await expect(page.getByText("Searching around your current location")).toBeVisible();

    await page.getByRole("button", { name: "Refine it yourself" }).click();
    await page.getByRole("group", { name: "Purpose" }).getByRole("button", { name: "Study" }).click();
    await page.getByRole("group", { name: "Vibe" }).getByRole("button", { name: "Quiet" }).click();
    await page.getByRole("group", { name: "Must have" }).getByRole("button", { name: "Wi-Fi" }).click();
    await page.getByRole("button", { name: "Find my café" }).click();

    await expect(page).toHaveURL(/view=results/);
    const heading = page.getByRole("heading", { level: 1 });
    await expect(heading).toContainText(/cafés? fits?/, { timeout: 15_000 });
    const best = page.locator('article[aria-labelledby="best-match"]');
    await expect(best).toHaveAccessibleName(/Demo (Quiet Pages Café|Focus Lab Coffee)/);
    await expect(best.getByText("Why this café?")).toBeVisible();
    await expect(best.getByText(/How the \d+% is made/)).toBeVisible();
    await expect(page.getByText(/Checked \d+ nearby cafés/)).toBeVisible();

    const name = (await best.getByRole("heading", { level: 2 }).innerText()).trim();
    await best.getByRole("link", { name: "View café" }).click();
    await expect(page).toHaveURL(/\/cafes\/demo_/);
    await expect(page.getByRole("heading", { level: 1, name })).toBeVisible();
    await expect(page).toHaveTitle(`${name} · CafeMatch`);
    expect(await page.evaluate(() => window.scrollY)).toBe(0);
    await expect(page.getByText("Menu not available online")).toBeVisible();

    await page.getByRole("button", { name: "Back" }).click();
    await expect(page).toHaveURL(/view=results/);
    await expect(page.locator('article[aria-labelledby="best-match"]')).toHaveAccessibleName(name);
    noErrors();
  });

  test("refreshing the results page keeps the results without errors", async ({ page }) => {
    const noErrors = failOnConsoleErrors(page);
    await page.goto("/match");
    await page.getByRole("button", { name: "Find my café" }).click();
    await expect(page.getByRole("heading", { level: 1 })).toContainText(/fit/, { timeout: 15_000 });
    await page.reload();
    await expect(page.getByRole("heading", { level: 1 })).toContainText(/fit/);
    noErrors();
  });

  test("nearby list: closest first, radius filter, directions link", async ({ page }) => {
    const noErrors = failOnConsoleErrors(page);
    await page.goto("/discover");
    await expect(page.getByText(/\d+ cafés within 2 km/)).toBeVisible();
    const rows = page.getByRole("list").filter({ has: page.getByRole("listitem") }).first().getByRole("listitem");
    expect(await rows.count()).toBeGreaterThan(3);

    await page.getByRole("button", { name: "1 km" }).click();
    await expect(page.getByText(/\d+ cafés? within 1 km/)).toBeVisible();

    const directions = page.getByRole("link", { name: /^Directions to / }).first();
    await expect(directions).toHaveAttribute("href", /google\.com\/maps\/dir\/\?api=1&destination=/);
    await expect(directions).toHaveAttribute("target", "_blank");
    noErrors();
  });
});

test.describe("A guest who won't share their location", () => {
  test.use({ permissions: [] });

  test("searches for a place by keyboard, and the choice follows them", async ({ page, context }) => {
    await context.clearPermissions();
    await page.addInitScript(() => {
      navigator.geolocation.getCurrentPosition = (_ok, err) =>
        setTimeout(() => err?.({ code: 1, message: "denied" } as GeolocationPositionError), 50);
    });
    await page.goto("/discover");
    await expect(page.getByText(/Location access is blocked/)).toBeVisible();

    const search = page.getByRole("combobox", { name: /Search for an area/ });
    await search.fill("gul");
    await expect(page.getByRole("option", { name: /Gulshan/ })).toBeVisible();
    await search.press("ArrowDown");
    await search.press("Enter");

    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Cafés around Gulshan.");
    await expect(page.getByText(/\d+ cafés within 2 km/)).toBeVisible();

    await page.goto("/match");
    await expect(page.getByText("Searching around Gulshan")).toBeVisible();
    await expect(page.getByRole("button", { name: "Find my café" })).toBeEnabled();
  });

  test("a search with no matches says so", async ({ page }) => {
    await page.addInitScript(() => {
      navigator.geolocation.getCurrentPosition = (_ok, err) =>
        setTimeout(() => err?.({ code: 1, message: "denied" } as GeolocationPositionError), 50);
    });
    await page.goto("/discover");
    await page.getByRole("combobox", { name: /Search for an area/ }).fill("zzzzqq");
    await expect(page.getByText("No places match “zzzzqq”.")).toBeVisible();
  });
});

test("coordinates in shared links are the ones used", async ({ page }) => {
  await page.goto(`/cafes/demo_00_${Math.round(DHANMONDI.latitude * 1e5)}_${Math.round(DHANMONDI.longitude * 1e5)}`);
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Demo Quiet Pages Café");
});
