import { createHash, randomInt, timingSafeEqual } from "node:crypto";
import { config } from "./config.ts";
import type { Queryable } from "./db.ts";
import { badRequest } from "./errors.ts";
import type { Mailer } from "./mail.ts";
import { rateLimit } from "./ratelimit.ts";

/** Sign in with email: the server mails a 6-digit code, and typing it in proves the address. */
export const CODE_DIGITS = 6;
export const CODE_LIFETIME_MS = 10 * 60_000;
/** Wrong tries per code. Five guesses at a million codes are no shortcut. */
export const MAX_ATTEMPTS = 5;
/** Asking again this soon sends nothing new; the code already sent still works. */
export const RESEND_AFTER_MS = 30_000;

/** Trimmed and lowercased. Throws if it can't be an address. */
export function normalizeEmail(input: string): string {
  const email = input.trim().toLowerCase();
  if (email.length > 254 || !/^[^\s@]+@[^\s@.]+(\.[^\s@.]+)+$/.test(email)) {
    throw badRequest("Enter a valid email address.", "invalid_email");
  }
  return email;
}

function hashCode(email: string, code: string): string {
  return createHash("sha256").update(`${email}:${code}`).digest("hex");
}

/** The app reviewers' address, whose code is fixed in REVIEW_SIGN_IN and never emailed. */
export function isReviewAddress(email: string): boolean {
  return config.reviewSignIn?.email === email;
}

/** Emails a new code, replacing any earlier one, unless one went out moments ago. */
export async function sendEmailCode(db: Queryable, email: string, mail: Mailer, now = new Date()): Promise<void> {
  await db.query("DELETE FROM email_codes WHERE expires_at <= $1", [now]);
  const [recent] = await db.query<{ created_at: Date | string }>("SELECT created_at FROM email_codes WHERE email = $1", [email]);
  if (recent && now.getTime() - new Date(recent.created_at).getTime() < RESEND_AFTER_MS) return;

  const code = String(randomInt(0, 10 ** CODE_DIGITS)).padStart(CODE_DIGITS, "0");
  await db.query(
    `INSERT INTO email_codes (email, code_hash, attempts, expires_at, created_at) VALUES ($1, $2, 0, $3, $4)
     ON CONFLICT (email) DO UPDATE SET
       code_hash = EXCLUDED.code_hash, attempts = 0, expires_at = EXCLUDED.expires_at, created_at = EXCLUDED.created_at`,
    [email, hashCode(email, code), new Date(now.getTime() + CODE_LIFETIME_MS), now],
  );
  try {
    await mail.sendSignInCode(email, code);
  } catch (error) {
    // Nothing went out, so there's nothing to wait for before trying again.
    await db.query("DELETE FROM email_codes WHERE email = $1", [email]);
    throw error;
  }
}

/** Checks a code. Each works once, for 10 minutes, and wrong tries use it up. */
export async function confirmEmailCode(db: Queryable, email: string, input: string, now = new Date()): Promise<void> {
  const code = input.replace(/[\s-]/g, "");
  if (!new RegExp(`^\\d{${CODE_DIGITS}}$`).test(code)) {
    throw badRequest(`Enter the ${CODE_DIGITS}-digit code from the email.`, "code_wrong");
  }
  const review = config.reviewSignIn;
  if (review?.email === email) {
    // This code never changes, so limit the tries from everywhere together.
    rateLimit("review", 30, 60 * 60_000, now.getTime());
    if (timingSafeEqual(Buffer.from(code), Buffer.from(review.code))) return;
    throw badRequest("That code isn't right. Check the email and try again.", "code_wrong");
  }
  // Counting the try first means parallel guesses can't get past the limit.
  const [row] = await db.query<{ code_hash: string; attempts: number }>(
    "UPDATE email_codes SET attempts = attempts + 1 WHERE email = $1 AND expires_at > $2 RETURNING code_hash, attempts",
    [email, now],
  );
  if (!row || row.attempts > MAX_ATTEMPTS) throw noLongerWorks();

  if (!timingSafeEqual(Buffer.from(hashCode(email, code)), Buffer.from(row.code_hash))) {
    if (row.attempts < MAX_ATTEMPTS) {
      throw badRequest("That code isn't right. Check the email and try again.", "code_wrong");
    }
    await db.query("DELETE FROM email_codes WHERE email = $1", [email]);
    throw badRequest("That was the last try for this code. Ask for a new one.", "code_expired");
  }
  // Used once only: a second sign-in racing this one finds nothing to delete.
  const used = await db.query("DELETE FROM email_codes WHERE email = $1 AND code_hash = $2 RETURNING email", [email, row.code_hash]);
  if (used.length === 0) throw noLongerWorks();
}

const noLongerWorks = () => badRequest("That code no longer works. Ask for a new one.", "code_expired");
