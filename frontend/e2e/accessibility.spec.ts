import AxeBuilder from "@axe-core/playwright";

import { expect, test } from "./fixtures";

const PAGES = ["/", "/match", "/discover", "/cafes/demo_00_2374610_9037420", "/no-such-page"];

for (const path of PAGES) {
  test(`no serious accessibility violations on ${path}`, async ({ page }) => {
    await page.goto(path);
    await page.waitForLoadState("networkidle");
    // Let entrance animations finish so contrast is measured on final colours.
    await page.waitForTimeout(2000);
    const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa"]).analyze();
    const serious = results.violations.filter((v) => v.impact === "serious" || v.impact === "critical");
    expect(
      serious.map((v) => `${v.id}: ${v.help} (${v.nodes.length}) e.g. ${v.nodes[0]?.target.join(" ")}`),
    ).toEqual([]);
  });
}

test("the match flow works with the keyboard alone", async ({ page }) => {
  await page.goto("/match");
  await expect(page.getByText("Searching around your current location")).toBeVisible();
  // Start from the top of the document, as a keyboard user arriving on the page does.
  await page.evaluate(() => (document.activeElement as HTMLElement | null)?.blur());
  await page.keyboard.press("Tab");
  await expect(page.getByRole("link", { name: "Skip to content" })).toBeFocused();
  await page.getByLabel("Describe the café you want").focus();
  await page.keyboard.type("quiet place to read");
  await page.keyboard.press("Control+Enter");
  await expect(page.getByRole("heading", { level: 1 })).toContainText(/fit|Nothing/, { timeout: 20_000 });
});
