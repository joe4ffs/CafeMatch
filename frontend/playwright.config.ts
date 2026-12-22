import { defineConfig, devices } from "@playwright/test";

const mvnw = process.platform === "win32" ? "mvnw.cmd" : "./mvnw";

/**
 * End-to-end tests against a production build of the app in demo mode (fictional cafés, no Google
 * quota used). Both servers start automatically unless they're already running; the web app gets
 * its own build folder and port, so a dev server on :3000 is left alone.
 */
const PORT = 3200;
export default defineConfig({
  testDir: "./e2e",
  timeout: 45_000,
  expect: { timeout: 10_000 },
  fullyParallel: true,
  workers: process.env.CI ? 2 : 4,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [["github"], ["html", { open: "never" }]] : [["list"], ["html", { open: "never" }]],
  use: {
    baseURL: `http://localhost:${PORT}`,
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
    locale: "en-US",
    timezoneId: "Asia/Dhaka",
  },
  projects: [
    { name: "desktop", use: { ...devices["Desktop Chrome"] } },
    { name: "mobile", use: { ...devices["Pixel 7"] } },
  ],
  webServer: [
    {
      command: `${mvnw} -q spring-boot:run`,
      cwd: "../backend",
      url: "http://localhost:8080/api/health",
      env: { PLACES_PROVIDER: "demo" },
      reuseExistingServer: !process.env.CI,
      timeout: 180_000,
    },
    {
      command: `npm run build && npm run start -- -p ${PORT}`,
      url: `http://localhost:${PORT}`,
      env: { NEXT_DIST_DIR: ".next-e2e" },
      reuseExistingServer: !process.env.CI,
      timeout: 300_000,
    },
  ],
});
