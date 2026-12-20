import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { verifyAppleIdentity } from "../../lib/apple.ts";
import { clientAddress } from "../../lib/auth.ts";
import { db } from "../../lib/db.ts";
import { rateLimit } from "../../lib/ratelimit.ts";
import { createSession, createUser, findUserByAppleSub, toProfile } from "../../lib/users.ts";
import { displayName, object, optionalString, requiredString, timezone } from "../../lib/validate.ts";

/** Signs in with an Apple identity token, creating the account the first time. */
export default defineHandler(async (event) => {
  rateLimit(`auth:${clientAddress(event)}`, 30, 10 * 60_000);
  const body = object(await readBody(event));
  const identityToken = requiredString(body, "identityToken", { max: 10_000 });
  const nonce = requiredString(body, "nonce", { max: 200 });
  const { sub } = await verifyAppleIdentity(identityToken, nonce);

  const database = await db();
  let user = await findUserByAppleSub(database, sub);
  const isNew = !user;
  if (!user) {
    // Apple shares the name only on the very first sign-in; the app asks for one after.
    let name = "Walker";
    try {
      name = displayName(optionalString(body, "name") ?? "");
    } catch {}
    try {
      user = await createUser(database, { appleSub: sub, name, timezone: timezone(optionalString(body, "timezone")) });
    } catch {
      // Two sign-ins racing for the same new account: the other one created it.
      user = await findUserByAppleSub(database, sub);
      if (!user) throw new Error("Could not create account");
    }
  }
  const token = await createSession(database, user.id);
  return { token, profile: toProfile(user), isNew };
});
