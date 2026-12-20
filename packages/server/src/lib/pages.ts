/** The few web pages: a home page and friend invites. Same look as the app: chalk, ink and one yellow action. */

/** Avatar colors, in the app's order (`Palette.swift`). */
export const PALETTE = ["#D23A2E", "#2456C8", "#E0A100", "#23924F", "#0B8E9C", "#6E4FE0", "#E0661A", "#D5547C"];

/** A page response. Values inside `markup` are already escaped where they're built. */
export function htmlResponse(markup: string, status = 200): Response {
  return new Response(markup, {
    status,
    headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store", "x-content-type-options": "nosniff" },
  });
}

export function escapeHtml(value: string): string {
  return value.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
}

export function formatCode(code: string): string {
  return `${code.slice(0, 3)}-${code.slice(3)}`;
}

export function page({ title, description, body }: { title: string; description: string; body: string }): string {
  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="color-scheme" content="light dark">
<title>${escapeHtml(title)}</title>
<meta name="description" content="${escapeHtml(description)}">
<meta property="og:title" content="${escapeHtml(title)}">
<meta property="og:description" content="${escapeHtml(description)}">
<style>
  :root {
    --ground: #E9ECE8; --surface: #FAFBF9; --sunken: #DDE1DC; --ink: #13202D; --ink-soft: #5A6571;
    --line: #D2D7D1; --yellow: #F4B400; --on-yellow: #13202D; --steps: #23924F; --screen: #2456C8;
  }
  @media (prefers-color-scheme: dark) {
    :root { --ground: #15171A; --surface: #1F2226; --sunken: #0F1113; --ink: #ECEFF1; --ink-soft: #9AA4AE;
      --line: #2E3238; --steps: #4CC27F; --screen: #6D93F2; }
  }
  * { box-sizing: border-box; }
  body {
    margin: 0; min-height: 100dvh; background: var(--ground); color: var(--ink);
    font: 17px/1.45 -apple-system, BlinkMacSystemFont, system-ui, sans-serif;
    display: grid; place-items: center; padding: 32px 20px env(safe-area-inset-bottom);
  }
  main { width: 100%; max-width: 420px; }
  .stamp { font-weight: 900; font-stretch: 125%; font-variation-settings: "wdth" 125; letter-spacing: -0.01em; }
  h1 { font-size: 34px; line-height: 1.08; margin: 18px 0 10px; }
  p { color: var(--ink-soft); margin: 0 0 16px; }
  .card { background: var(--surface); border-radius: 26px; padding: 26px 22px; }
  .avatar { width: 72px; height: 72px; border-radius: 50%; display: grid; place-items: center; font-size: 38px; }
  .bars { display: flex; gap: 3px; width: 72px; }
  .bars span { height: 8px; border-radius: 4px; flex: 1; }
  .code { display: inline-block; margin: 4px 0 22px; padding: 10px 16px; border-radius: 14px; background: var(--sunken);
    font-size: 26px; letter-spacing: 0.08em; }
  .button { display: flex; align-items: center; justify-content: center; min-height: 58px; border-radius: 18px;
    background: var(--yellow); color: var(--on-yellow); text-decoration: none; font-size: 17px; }
  .button:active { transform: scale(0.97); }
  .secondary { display: block; text-align: center; margin-top: 14px; color: var(--ink); font-weight: 600; text-decoration: none; }
  .fine { font-size: 14px; margin-top: 20px; text-align: center; }
  ul.rules { list-style: none; padding: 0; margin: 18px 0 0; display: grid; gap: 10px; }
  ul.rules li { display: flex; gap: 10px; align-items: baseline; color: var(--ink); }
  ul.rules b { min-width: 3.4em; }
</style>
</head>
<body><main>${body}</main></body>
</html>`;
}

const brandBars = `<div class="bars" aria-hidden="true"><span style="background:var(--steps)"></span><span style="background:var(--yellow)"></span><span style="background:var(--screen)"></span></div>`;

export function homePage(): string {
  return page({
    title: "Screen & Steps",
    description: "Walk more, scroll less, and see which of your friends wears the crown.",
    body: `<div class="card">
  ${brandBars}
  <h1 class="stamp">Less screen.<br>More steps.</h1>
  <p>A friendly competition: steps earn points, screen time costs them. Lead all your friends over 7 days and you wear the crown.</p>
  <ul class="rules">
    <li><b class="stamp" style="color:var(--steps)">+1</b> for every 100 steps</li>
    <li><b class="stamp" style="color:var(--screen)">±1</b> for every 3 minutes under or over 4 hours of screen time</li>
  </ul>
</div>`,
  });
}

export function invitePage(
  owner: { name: string; avatar: string; color: number },
  code: string,
  stores: { appStoreUrl?: string; playStoreUrl?: string } = {},
): string {
  const name = escapeHtml(owner.name);
  const color = PALETTE[owner.color % PALETTE.length]!;
  const appLink = `screenandsteps://add/${code}`;
  return page({
    title: `${owner.name} invited you to Screen & Steps`,
    description: `Join ${owner.name}: walk more, scroll less, and see who wears the crown.`,
    body: `<div class="card">
  <div class="avatar" style="background:${color}2E">${escapeHtml(owner.avatar)}</div>
  <h1 class="stamp">${name} invited you</h1>
  <p>Compete with ${name} on Screen &amp; Steps. Steps earn points, screen time costs them, and whoever leads their friends over 7 days wears the crown.</p>
  <div class="code stamp" aria-label="Friend code">${formatCode(code)}</div>
  <a class="button stamp" href="${appLink}">Open in Screen &amp; Steps</a>
  ${stores.appStoreUrl ? `<a class="secondary" href="${escapeHtml(stores.appStoreUrl)}">Get it on the App Store</a>` : ""}
  ${stores.playStoreUrl ? `<a class="secondary" href="${escapeHtml(stores.playStoreUrl)}">Get it on Google Play</a>` : ""}
  <p class="fine">Already have the app? Open it, go to Friends and enter the code.</p>
</div>`,
  });
}

export function missingInvitePage(): string {
  return page({
    title: "Invite not found",
    description: "This invite link doesn't work anymore.",
    body: `<div class="card">
  ${brandBars}
  <h1 class="stamp">This invite doesn't work anymore</h1>
  <p>The code may have been replaced with a new one. Ask your friend to send their invite again.</p>
</div>`,
  });
}
