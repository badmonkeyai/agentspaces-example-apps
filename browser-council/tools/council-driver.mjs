/**
 * The headless browser driver of the fleet test and the demo (the pattern of
 * packages/webrtc/test/two-browser-driver.ts): opens the gallery's pages in headless Chromium in
 * the roles asked for, prints one JSON line per event, and takes commands on stdin:
 *
 *   board              the gallery's scoreboard and connection status
 *   resident           the resident tab's state and the ballots it cast
 *   notes <n>          the caucus dialer sends n whip notes over the direct channel and waits for the echoes
 *   stop               close everything
 *
 *   node tools/council-driver.mjs <galleryUrl> <roles: gallery,resident,caucus> [maxSeconds]
 *
 * The wss listener presents the Speaker's identity-endorsed certificate, so the browser is
 * launched ignoring certificate errors; a deployed gallery would use a CA-issued certificate.
 * Chromium hides a page's local addresses behind mDNS names (`<uuid>.local`) by default, and on a
 * machine that does not resolve them two pages in one browser never connect, so the caucus would
 * wait for nothing: WebRtcHideLocalIpsWithMdns is disabled for these pages.
 */

import { createInterface } from "node:readline";
import { tool } from "./paths.mjs";

const [gallery, rolesArg = "gallery,resident,caucus", maxSeconds = "600"] = process.argv.slice(2);
const roles = rolesArg.split(",").map((r) => r.trim()).filter((r) => r.length > 0);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const say = (event) => console.log(JSON.stringify(event));

async function main() {
  const playwright = tool("playwright");
  const browser = await playwright.chromium.launch({
    args: ["--ignore-certificate-errors", "--disable-features=WebRtcHideLocalIpsWithMdns"],
  });
  const context = await browser.newContext({ ignoreHTTPSErrors: true });
  const pages = {};
  const open = async (role, path) => {
    const page = await context.newPage();
    page.on("pageerror", (e) => say({ event: "pageerror", role, message: e.message }));
    page.on("console", (m) => { if (m.type() === "error") { say({ event: "consoleerror", role, message: m.text() }); } });
    await page.goto(new URL(path, gallery).href);
    pages[role] = page;
    return page;
  };
  const timeout = (Number(maxSeconds) + 30) * 1000;
  try {
    if (roles.includes("gallery")) {
      const page = await open("gallery", "/");
      // Joined, and the session established: the first frame sent under the session key.
      await page.waitForFunction(() => window.council !== undefined
        && ((window.council.status()?.sessionFramesSent ?? 0) > 0 || window.council.error !== null), undefined, { timeout });
      say({ event: "gallery", status: await page.evaluate(() => window.council.status()),
        error: await page.evaluate(() => window.council.error) });
    }
    if (roles.includes("resident")) {
      const page = await open("resident", "/resident.html");
      await page.waitForFunction(() => window.resident.peerId !== null || window.resident.error !== null, undefined, { timeout });
      say({ event: "resident", peerId: await page.evaluate(() => window.resident.peerId),
        shared: await page.evaluate(() => window.resident.shared), error: await page.evaluate(() => window.resident.error) });
    }
    if (roles.includes("caucus")) {
      const acceptor = await open("acceptor", `/caucus.html?role=acceptor&maxSeconds=${maxSeconds}`);
      await sleep(1500);
      const dialer = await open("dialer", `/caucus.html?role=dialer&maxSeconds=${maxSeconds}`);
      for (const page of [acceptor, dialer]) {
        await page.waitForFunction(() => window.caucus !== undefined && (window.caucus.open || window.caucus.reason !== undefined),
          undefined, { timeout }).catch(() => undefined);
      }
      const a = await acceptor.evaluate(() => window.caucus);
      const d = await dialer.evaluate(() => window.caucus);
      say({ event: "caucus", ok: Boolean(a?.ok && d?.ok), acceptor: a, dialer: d });
    }
    say({ event: "ready", roles });
    await new Promise((resolve) => {
      const deadline = setTimeout(resolve, Number(maxSeconds) * 1000);
      process.once("SIGTERM", resolve);
      process.once("SIGINT", resolve);
      createInterface({ input: process.stdin }).on("line", async (line) => {
        const [command, argument] = line.trim().split(/\s+/);
        try {
          if (command === "stop") {
            clearTimeout(deadline);
            resolve();
          } else if (command === "board" && pages.gallery !== undefined) {
            say({ event: "board", status: await pages.gallery.evaluate(() => window.council.status()),
              rows: await pages.gallery.evaluate(() => window.council.rows()) });
          } else if (command === "resident" && pages.resident !== undefined) {
            say({ event: "resident-state", ...(await pages.resident.evaluate(() => ({ peerId: window.resident.peerId,
              state: window.resident.state, votes: window.resident.votes, error: window.resident.error }))) });
          } else if (command === "notes" && pages.dialer !== undefined) {
            const result = await pages.dialer.evaluate((n) => window.sendNotes(n), Number(argument ?? "1"));
            say({ event: "notes", ...result, acceptorReceived: await pages.acceptor.evaluate(() => window.caucus.received.length),
              dialerSent: await pages.dialer.evaluate(() => window.caucus.sent) });
          } else {
            say({ event: "unknown", command });
          }
        } catch (e) {
          say({ event: "error", command, reason: e instanceof Error ? e.message : String(e) });
        }
      }).on("close", () => { clearTimeout(deadline); resolve(); });
    });
    say({ event: "done" });
    return 0;
  } finally {
    await browser.close();
  }
}

main().then((code) => process.exit(code), (e) => {
  say({ event: "error", reason: String(e instanceof Error ? e.message : e) });
  process.exit(1);
});
