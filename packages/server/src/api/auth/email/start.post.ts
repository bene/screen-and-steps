import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { clientAddress } from "../../../lib/auth.ts";
import { db } from "../../../lib/db.ts";
import { isReviewAddress, normalizeEmail, sendEmailCode } from "../../../lib/email.ts";
import { mailer } from "../../../lib/mail.ts";
import { rateLimit } from "../../../lib/ratelimit.ts";
import { object, requiredString } from "../../../lib/validate.ts";

/**
 * Emails a sign-in code. The answer is the same whether or not the address has an account,
 * and the limits keep anyone from flooding an inbox.
 */
export default defineHandler(async (event) => {
  rateLimit(`email:${clientAddress(event)}`, 10, 10 * 60_000);
  const body = object(await readBody(event));
  const email = normalizeEmail(requiredString(body, "email", { max: 320 }));
  rateLimit(`email:${email}`, 5, 60 * 60_000);
  if (isReviewAddress(email)) return { email };
  await sendEmailCode(await db(), email, mailer());
  return { email };
});
