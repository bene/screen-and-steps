import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { clientAddress } from "../../../lib/auth.ts";
import { db } from "../../../lib/db.ts";
import { confirmEmailCode, normalizeEmail } from "../../../lib/email.ts";
import { rateLimit } from "../../../lib/ratelimit.ts";
import { signIn } from "../../../lib/signin.ts";
import { object, optionalString, requiredString } from "../../../lib/validate.ts";

/** Signs in with an emailed code, creating the account the first time. */
export default defineHandler(async (event) => {
  rateLimit(`auth:${clientAddress(event)}`, 30, 10 * 60_000);
  const body = object(await readBody(event));
  const email = normalizeEmail(requiredString(body, "email", { max: 320 }));
  const code = requiredString(body, "code", { max: 20 });
  const database = await db();
  await confirmEmailCode(database, email, code);
  return signIn(database, {
    provider: "email",
    sub: email,
    name: optionalString(body, "name"),
    timezone: optionalString(body, "timezone"),
  });
});
