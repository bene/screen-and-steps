import assert from "node:assert/strict";
import { after, afterEach, before, beforeEach, test } from "node:test";
import { type Database, openDatabase } from "../src/lib/db.ts";
import { CODE_LIFETIME_MS, confirmEmailCode, isReviewAddress, normalizeEmail, RESEND_AFTER_MS, sendEmailCode } from "../src/lib/email.ts";
import { type Mailer, mailer, signInCodeEmail } from "../src/lib/mail.ts";
import { migrate } from "../src/lib/migrations.ts";
import { resetRateLimits } from "../src/lib/ratelimit.ts";
import { PLACEHOLDER_NAME, signIn } from "../src/lib/signin.ts";

let db: Database;
let sent: { to: string; code: string }[];
const inbox: Mailer = {
  async sendSignInCode(to, code) {
    sent.push({ to, code });
  },
};
const lastCode = () => sent.at(-1)!.code;
const T0 = new Date("2026-12-20T10:00:00Z");
const later = (ms: number) => new Date(T0.getTime() + ms);

before(async () => {
  db = await openDatabase({ url: "", dir: "memory://" });
  await migrate(db);
});

after(async () => {
  await db.close();
});

beforeEach(async () => {
  sent = [];
  await db.exec("DELETE FROM email_codes; DELETE FROM users;");
});

afterEach(() => {
  delete process.env.SMTP_URL;
  delete process.env.ALLOW_DEV_LOGIN;
  delete process.env.REVIEW_SIGN_IN;
  resetRateLimits();
});

test("addresses are trimmed and lowercased, and must look like addresses", () => {
  assert.equal(normalizeEmail("  Robin@Example.COM "), "robin@example.com");
  assert.equal(normalizeEmail("r.o+steps@mail.example.co.uk"), "r.o+steps@mail.example.co.uk");
  for (const bad of ["", "robin", "robin@", "robin@example", "rob in@example.com", "robin@@example.com", "robin@example..com"]) {
    assert.throws(() => normalizeEmail(bad), /valid email/, bad);
  }
});

test("a code signs in once; the same address finds the same account", async () => {
  await sendEmailCode(db, "robin@example.com", inbox, T0);
  assert.equal(sent.length, 1);
  assert.equal(sent[0]!.to, "robin@example.com");
  assert.match(lastCode(), /^\d{6}$/);
  const [stored] = await db.query<{ code_hash: string }>("SELECT code_hash FROM email_codes");
  assert.notEqual(stored!.code_hash, lastCode(), "only a hash is kept");

  const code = lastCode();
  const wrong = code === "000000" ? "000001" : "000000";
  await assert.rejects(confirmEmailCode(db, "robin@example.com", wrong, later(1000)), /isn't right/);
  await assert.rejects(confirmEmailCode(db, "robin@example.com", "12345", later(1000)), /6-digit code/);
  await confirmEmailCode(db, "robin@example.com", `${code.slice(0, 3)} ${code.slice(3)}`, later(2000));
  await assert.rejects(confirmEmailCode(db, "robin@example.com", code, later(3000)), /no longer works/, "used once only");

  const first = await signIn(db, { provider: "email", sub: "robin@example.com" });
  assert.equal(first.isNew, true);
  assert.equal(first.profile.name, PLACEHOLDER_NAME, "the app asks for a name next");
  const again = await signIn(db, { provider: "email", sub: "robin@example.com" });
  assert.equal(again.isNew, false);
  assert.equal(again.profile.id, first.profile.id);
  const google = await signIn(db, { provider: "google", sub: "robin@example.com" });
  assert.notEqual(google.profile.id, first.profile.id, "an email account is its own account");
});

test("asking again within 30 seconds sends nothing; later it replaces the code", async () => {
  await sendEmailCode(db, "sam@example.com", inbox, T0);
  const firstCode = lastCode();
  await sendEmailCode(db, "sam@example.com", inbox, later(RESEND_AFTER_MS - 1000));
  assert.equal(sent.length, 1);

  await sendEmailCode(db, "sam@example.com", inbox, later(RESEND_AFTER_MS + 1000));
  assert.equal(sent.length, 2);
  if (lastCode() !== firstCode) {
    await assert.rejects(confirmEmailCode(db, "sam@example.com", firstCode, later(RESEND_AFTER_MS + 2000)), /isn't right/);
  }
  await confirmEmailCode(db, "sam@example.com", lastCode(), later(RESEND_AFTER_MS + 3000));
});

test("codes expire after 10 minutes", async () => {
  await sendEmailCode(db, "kim@example.com", inbox, T0);
  await assert.rejects(confirmEmailCode(db, "kim@example.com", lastCode(), later(CODE_LIFETIME_MS + 1)), /no longer works/);
  await assert.rejects(confirmEmailCode(db, "nobody@example.com", "123456", T0), /no longer works/);
});

test("five wrong tries use the code up", async () => {
  await sendEmailCode(db, "jo@example.com", inbox, T0);
  const code = lastCode();
  const wrong = code === "000000" ? "000001" : "000000";
  for (let i = 0; i < 4; i++) {
    await assert.rejects(confirmEmailCode(db, "jo@example.com", wrong, later(1000)), /isn't right/);
  }
  await assert.rejects(confirmEmailCode(db, "jo@example.com", wrong, later(1000)), /last try/);
  await assert.rejects(confirmEmailCode(db, "jo@example.com", code, later(1000)), /no longer works/);

  // A new code starts over.
  await sendEmailCode(db, "jo@example.com", inbox, later(2000));
  await confirmEmailCode(db, "jo@example.com", lastCode(), later(3000));
});

test("a failed send can be retried at once", async () => {
  const broken: Mailer = {
    async sendSignInCode() {
      throw new Error("SMTP down");
    },
  };
  await assert.rejects(sendEmailCode(db, "alex@example.com", broken, T0), /SMTP down/);
  await sendEmailCode(db, "alex@example.com", inbox, later(1000));
  assert.equal(sent.length, 1);
});

test("without SMTP_URL, email sign-in is off unless the server is for development", async () => {
  assert.throws(() => mailer(), /isn't set up/);
  process.env.ALLOW_DEV_LOGIN = "true";
  const log = mailer();
  await log.sendSignInCode("dev@example.com", "123456");

  const email = signInCodeEmail("042917");
  assert.match(email.subject, /^042917 /, "the code leads the subject, for notifications and autofill");
  assert.match(email.text, /042917/);
  assert.match(email.html, /042917/);
});

test("the review address signs in with its fixed code, again and again; nobody else does", async () => {
  await assert.rejects(confirmEmailCode(db, "review@example.com", "482913", T0), /no longer works/, "off by default");

  process.env.REVIEW_SIGN_IN = "Review@example.com:482913";
  assert.equal(isReviewAddress("review@example.com"), true);
  assert.equal(isReviewAddress("robin@example.com"), false);
  await confirmEmailCode(db, "review@example.com", "482 913", T0);
  await confirmEmailCode(db, "review@example.com", "482913", later(CODE_LIFETIME_MS * 10));
  await assert.rejects(confirmEmailCode(db, "review@example.com", "482914", T0), /isn't right/);
  await assert.rejects(confirmEmailCode(db, "robin@example.com", "482913", T0), /no longer works/);

  process.env.REVIEW_SIGN_IN = "review@example.com:1234";
  assert.equal(isReviewAddress("review@example.com"), false, "a malformed setting turns it off");
});

test("guessing the review code runs into a limit", async () => {
  process.env.REVIEW_SIGN_IN = "review@example.com:482913";
  for (let i = 0; i < 30; i++) await assert.rejects(confirmEmailCode(db, "review@example.com", "000000", T0), /isn't right/);
  await assert.rejects(confirmEmailCode(db, "review@example.com", "482913", T0), /Too many tries/);
  await confirmEmailCode(db, "review@example.com", "482913", later(61 * 60_000));
});
