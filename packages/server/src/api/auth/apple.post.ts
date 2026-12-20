import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { verifyAppleIdentity } from "../../lib/apple.ts";
import { clientAddress } from "../../lib/auth.ts";
import { db } from "../../lib/db.ts";
import { rateLimit } from "../../lib/ratelimit.ts";
import { signIn } from "../../lib/signin.ts";
import { object, optionalString, requiredString } from "../../lib/validate.ts";

/** Signs in with an Apple identity token, creating the account the first time. */
export default defineHandler(async (event) => {
  rateLimit(`auth:${clientAddress(event)}`, 30, 10 * 60_000);
  const body = object(await readBody(event));
  const identityToken = requiredString(body, "identityToken", { max: 10_000 });
  const nonce = requiredString(body, "nonce", { max: 200 });
  const { sub } = await verifyAppleIdentity(identityToken, nonce);
  // Apple shares the name only on the very first sign-in; the app asks for one after.
  return signIn(await db(), {
    provider: "apple",
    sub,
    name: optionalString(body, "name"),
    timezone: optionalString(body, "timezone"),
  });
});
