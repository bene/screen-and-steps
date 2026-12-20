import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { clientAddress } from "../../lib/auth.ts";
import { db } from "../../lib/db.ts";
import { verifyGoogleIdentity } from "../../lib/google.ts";
import { rateLimit } from "../../lib/ratelimit.ts";
import { signIn } from "../../lib/signin.ts";
import { object, optionalString, requiredString } from "../../lib/validate.ts";

/** Signs in with a Google ID token from the Android app, creating the account the first time. */
export default defineHandler(async (event) => {
  rateLimit(`auth:${clientAddress(event)}`, 30, 10 * 60_000);
  const body = object(await readBody(event));
  const idToken = requiredString(body, "idToken", { max: 10_000 });
  const nonce = requiredString(body, "nonce", { max: 200 });
  const { sub, givenName } = await verifyGoogleIdentity(idToken, nonce);
  return signIn(await db(), {
    provider: "google",
    sub,
    name: optionalString(body, "name") ?? givenName,
    timezone: optionalString(body, "timezone"),
  });
});
