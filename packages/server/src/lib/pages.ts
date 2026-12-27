/** The few web pages: a home page, friend invites, the privacy policy and account deletion. Same look as the app: chalk, ink and one yellow action. */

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

export function page({ title, description, body, doc = false }: { title: string; description: string; body: string; doc?: boolean }): string {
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
  .links { display: flex; flex-wrap: wrap; justify-content: center; gap: 6px 20px; margin-top: 20px; font-size: 14px; }
  .links a { color: var(--ink-soft); }
  .doc { max-width: 680px; }
  .doc h2 { font-size: 20px; line-height: 1.25; margin: 30px 0 8px; }
  .doc p, .doc li { color: var(--ink); }
  .doc a { color: inherit; }
  .doc ul, .doc ol { margin: 0 0 16px; padding-left: 22px; }
  .doc li { margin-bottom: 6px; }
  ul.rules { list-style: none; padding: 0; margin: 18px 0 0; display: grid; gap: 10px; }
  ul.rules li { display: flex; gap: 10px; align-items: baseline; color: var(--ink); }
  ul.rules b { min-width: 3.4em; }
</style>
</head>
<body><main${doc ? ' class="doc"' : ""}>${body}</main></body>
</html>`;
}

const brandBars = `<div class="bars" aria-hidden="true"><span style="background:var(--steps)"></span><span style="background:var(--yellow)"></span><span style="background:var(--screen)"></span></div>`;

const links = `<nav class="links"><a href="/">Screen &amp; Steps</a><a href="/privacy">Privacy policy</a><a href="/delete-account">Delete your account</a></nav>`;

export function homePage(stores: { appStoreUrl?: string; playStoreUrl?: string } = {}): string {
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
  ${stores.appStoreUrl ? `<a class="secondary" href="${escapeHtml(stores.appStoreUrl)}">Get it on the App Store</a>` : ""}
  ${stores.playStoreUrl ? `<a class="secondary" href="${escapeHtml(stores.playStoreUrl)}">Get it on Google Play</a>` : ""}
</div>
${links}`,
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

interface Publisher {
  name?: string;
  email?: string;
}

/** Without CONTACT_EMAIL, the store listings still show a developer contact. */
function contact({ email }: Publisher): string {
  if (!email) return "the developer contact on the app's App Store or Google Play page";
  const address = escapeHtml(email);
  return `<a href="mailto:${address}">${address}</a>`;
}

/**
 * The privacy policy both stores link to. Keep it true: change it (and the date) along with
 * anything the apps read, the server stores or a provider gets to see.
 */
export function privacyPage(publisher: Publisher = {}): string {
  const runBy = publisher.name ? `Screen &amp; Steps is run by ${escapeHtml(publisher.name)}. ` : "";
  return page({
    doc: true,
    title: "Privacy policy · Screen & Steps",
    description: "What Screen & Steps collects, who sees it, and how to delete it.",
    body: `<div class="card">
  ${brandBars}
  <h1 class="stamp">Privacy policy</h1>
  <p>Last updated: 27 December 2026</p>
  <p>${runBy}This policy covers the Screen &amp; Steps apps for iPhone and Android, their widgets, and this website. Questions and requests go to ${contact(publisher)}.</p>
  <p><strong>In short:</strong> the app sends your daily steps and screen minutes to our server so you and your friends can compare scores. Which apps you use stays on your phone. There are no ads, no analytics and no tracking, and your data is never sold.</p>

  <h2>What we collect</h2>
  <ul>
    <li><strong>Your account:</strong> an ID from Apple or Google, or your email address, depending on how you sign in. If Apple or Google shares your first name, it becomes your display name until you change it.</li>
    <li><strong>Your profile:</strong> the name, emoji and color you pick, your friend code, and your time zone, so your days start and end at the right time.</li>
    <li><strong>Steps:</strong> your total for each day, read from Health Connect on Android or Apple Health on iPhone, if you allow it. No other health data is read.</li>
    <li><strong>Screen time:</strong> how many minutes you spent in apps each day, if you turn it on, and whether every app counts or only some. On Android this comes from usage access, on iPhone from Screen Time. The names of the apps you use, or choose to count, never leave your phone.</li>
    <li><strong>Friends:</strong> who you're friends with in the app.</li>
  </ul>
  <p>Steps and screen time are also read and sent while the app is closed, so the leaderboard and widgets stay current. Both are optional, and you can turn them off at any time in the app or in your phone's settings.</p>
  <p>To stop abuse, the server counts recent requests by IP address, and sign-in codes by email address. These counts stay in its memory and are not added to your account.</p>

  <h2>What we use it for</h2>
  <p>Only to run the app: to sign you in, work out your score and show you and your friends the leaderboard. We don't use your data for advertising, profiling, credit decisions or research, and we don't use it to train AI.</p>
  <p>Our use of information received from Health Connect follows the Health Connect Permissions policy, including its Limited Use requirements. Data from Apple Health is never used for advertising or shared with data brokers.</p>

  <h2>Who can see it</h2>
  <ul>
    <li><strong>Friends you add</strong> see your name, avatar, and steps, screen minutes and points for each of the last 7 days, how many friends you have, and whether your screen time counts every app or only some. Anyone you give your friend code can add themselves as a friend. You can remove a friend, or get a new code, at any time.</li>
    <li><strong>Anyone with your invite link or code</strong> sees your name and avatar.</li>
    <li><strong>Companies that work for us:</strong> the provider that hosts the server, and the provider that delivers sign-in emails. They handle the data only to provide that service.</li>
  </ul>
  <p>Apple or Google learn that you use the app if you sign in with them, under their own privacy policies. We share data with nobody else unless the law requires it.</p>

  <h2>How long we keep it</h2>
  <p>Until you delete your account. Deleting it removes your profile, sign-in details, daily history and friendships from the server. Sign-in codes work for 10 minutes and are stored only in hashed form. See <a href="/delete-account">how to delete your account</a>.</p>

  <h2>How we protect it</h2>
  <p>Everything between the app and the server travels over an encrypted connection (HTTPS). Your phone keeps your session in its secure storage, and the server stores only a hash of it.</p>

  <h2>Your rights</h2>
  <p>We process your profile and account to provide the service you signed up for, and your steps and screen time with your consent, which you can withdraw by turning them off. Counting requests to stop abuse is our legitimate interest. Depending on where you live, for example under the GDPR, you can ask for a copy of your data, have it corrected or deleted, restrict or object to its use, and complain to your data protection authority. Write to ${contact(publisher)}.</p>

  <h2>Children</h2>
  <p>Screen &amp; Steps is not meant for anyone under 16. If you think a child has an account, write to us and we'll delete it.</p>

  <h2>Changes</h2>
  <p>If this policy changes, the new version appears here with a new date. If we want to collect something new, the app asks first.</p>
</div>
${links}`,
  });
}

/** Google Play's data safety form links here: how to delete an account, also without the app. */
export function deleteAccountPage(publisher: Publisher = {}): string {
  return page({
    doc: true,
    title: "Delete your account · Screen & Steps",
    description: "How to delete your Screen & Steps account and everything stored with it.",
    body: `<div class="card">
  ${brandBars}
  <h1 class="stamp">Delete your account</h1>
  <p>You can delete your Screen &amp; Steps account, and all the data stored with it, at any time.</p>

  <h2>In the app</h2>
  <ol>
    <li>Open Screen &amp; Steps and go to <strong>Settings</strong>.</li>
    <li>Tap <strong>Delete account</strong> and confirm.</li>
  </ol>
  <p>The account is deleted right away.</p>

  <h2>Without the app</h2>
  <p>Write to ${contact(publisher)} and ask us to delete your account. Tell us how you sign in (Apple, Google or email), your name in the app and, if you know it, your friend code. If you sign in with email, write from that address. We may ask a question to make sure the account is yours, and delete it within 30 days.</p>

  <h2>What is deleted</h2>
  <p>Your name, avatar, friend code, sign-in details, daily steps and screen time, and friendships. Friends no longer see you. We keep nothing, and it can't be undone.</p>
</div>
${links}`,
  });
}
