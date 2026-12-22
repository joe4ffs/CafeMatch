import { expect, type Page, test as base } from "@playwright/test";

export const DHANMONDI = { latitude: 23.7461, longitude: 90.3742 };

/** A user who shares their location from Dhanmondi, Dhaka. */
export const test = base.extend({
  context: async ({ context }, provide) => {
    await context.grantPermissions(["geolocation"]);
    await context.setGeolocation(DHANMONDI);
    await provide(context);
  },
});

export { expect };

/** Fails the test on any uncaught page error or console error (what a reviewer would see in DevTools). */
export function failOnConsoleErrors(page: Page) {
  const errors: string[] = [];
  page.on("pageerror", (e) => errors.push(`pageerror: ${e.message}`));
  page.on("console", (m) => {
    if (m.type() === "error") errors.push(`console: ${m.text()}`);
  });
  return () => expect(errors, errors.join("\n")).toEqual([]);
}
