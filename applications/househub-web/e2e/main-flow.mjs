// Browser test of the main flow against the real backend (run in CI by .github/workflows/browser.yml).
// Steps: first-admin setup, sign-in, connect a display, then a parent PIN and a child's list tile.
import { readFileSync } from "node:fs";
import { chromium, expect } from "@playwright/test";

const SITE = process.env.SITE_URL ?? "http://localhost:4173";
const SERVER_LOG = process.env.SERVER_LOG ?? "server.log";
const PASSWORD = "correct-horse-battery";
const PIN = "4821";

/** The server logs the one-use setup code at startup. Read the latest one. */
function setupCode() {
  const matches = [...readFileSync(SERVER_LOG, "utf8").matchAll(/First-admin setup code: (\S+)/g)];
  if (matches.length === 0) throw new Error("No setup code in the server log");
  return matches[matches.length - 1][1];
}

async function csrfHeader(context) {
  const cookie = (await context.cookies(SITE)).find((c) => c.name === "househub_csrf");
  if (!cookie) throw new Error("No CSRF cookie after sign-in");
  return { "X-CSRF-Token": cookie.value };
}

const browser = await chromium.launch();
try {
  // 1. Admin browser: first-time setup, then sign-in.
  const admin = await browser.newContext({ viewport: { width: 960, height: 720 } });
  const adminPage = await admin.newPage();
  await adminPage.goto(SITE + "/");
  await adminPage.getByRole("button", { name: "First-time setup" }).click();
  await adminPage.getByLabel("Setup code").fill(setupCode());
  await adminPage.getByLabel("Household name").fill("The Test House");
  await adminPage.getByLabel("Your name").fill("Ian");
  await adminPage.getByLabel("Username").fill("ian");
  await adminPage.getByLabel("Password (12 or more characters)").fill(PASSWORD);
  await adminPage.getByRole("button", { name: "Create admin" }).click();
  await expect(adminPage.getByRole("heading", { name: "Sign in" })).toBeVisible();

  await adminPage.getByLabel("Username").fill("ian");
  await adminPage.getByLabel("Password", { exact: true }).fill(PASSWORD);
  await adminPage.locator("form").getByRole("button", { name: "Sign in" }).click();
  await expect(adminPage.getByRole("heading", { name: "Connect a display" })).toBeVisible();

  // Family setup through the API: a child, and a PIN for Ian.
  const headers = await csrfHeader(admin);
  const child = await admin.request.post(SITE + "/api/v1/members", {
    headers,
    data: { displayName: "Sam", colour: "#15803d" },
  });
  expect(child.status()).toBe(201);
  const pin = await admin.request.put(SITE + "/api/v1/me/display-pin", {
    headers,
    data: { currentPassword: PASSWORD, pin: PIN },
  });
  expect(pin.status()).toBe(204);

  // 2. Connect a display: the admin makes a code, the display enters it.
  await adminPage.getByRole("button", { name: "Make a code" }).click();
  const code = (await adminPage.locator(".hh-code-value").textContent())?.trim();
  if (!code) throw new Error("No pairing code shown");

  const wall = await browser.newContext({ viewport: { width: 1280, height: 800 } });
  const wallPage = await wall.newPage();
  await wallPage.goto(SITE + "/?mode=display");
  await wallPage.getByLabel("Code", { exact: true }).fill(code);
  await wallPage.getByRole("button", { name: "Connect" }).click();
  await expect(wallPage.getByRole("heading", { name: "Who is here?" })).toBeVisible();
  await expect(wallPage.getByRole("heading", { name: "Parents" })).toBeVisible();
  await expect(wallPage.getByRole("heading", { name: "Kids" })).toBeVisible();

  // 3. Parent: a wrong PIN is refused, then the right one opens the parent version.
  await wallPage.getByRole("button", { name: /Ian/ }).click();
  await expect(wallPage.getByRole("heading", { name: "Ian, enter your PIN" })).toBeVisible();
  const keys = wallPage.locator(".hh-keys");
  for (const digit of "0000") await keys.getByRole("button", { name: digit, exact: true }).click();
  await expect(wallPage.getByRole("alert")).toHaveText("That PIN is not right.");
  for (const digit of PIN) await keys.getByRole("button", { name: digit, exact: true }).click();
  await expect(wallPage.getByRole("heading", { name: "Parent version" })).toBeVisible();
  await wallPage.getByRole("button", { name: "Done" }).click();
  await expect(wallPage.getByRole("heading", { name: "Who is here?" })).toBeVisible();

  // 4. Child: one tap, no PIN, the child version opens.
  await wallPage.getByRole("button", { name: /Sam/ }).click();
  await expect(wallPage.getByRole("heading", { name: "Sam" })).toBeVisible();
  await expect(wallPage.getByText("Chores are coming soon.")).toBeVisible();

  console.log("Main flow passed: setup, sign-in, display pairing, parent PIN, child entry.");
} finally {
  await browser.close();
}
