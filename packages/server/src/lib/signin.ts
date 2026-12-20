import type { Queryable } from "./db.ts";
import { createSession, createUser, findUserByIdentity, type IdentityProvider, type Profile, toProfile } from "./users.ts";
import { displayName, timezone } from "./validate.ts";

/** Name for a new account when the sign-in didn't share one; the app asks for a real one next. */
export const PLACEHOLDER_NAME = "Walker";

/**
 * Signs in with a verified Apple or Google account or email address, creating the Screen & Steps
 * account the first time. Returns a new session token.
 */
export async function signIn(
  db: Queryable,
  input: { provider: IdentityProvider; sub: string; name?: string; timezone?: string },
): Promise<{ token: string; profile: Profile; isNew: boolean }> {
  let user = await findUserByIdentity(db, input.provider, input.sub);
  const isNew = !user;
  if (!user) {
    let name = PLACEHOLDER_NAME;
    try {
      name = displayName(input.name ?? "");
    } catch {}
    const ids = { apple: { appleSub: input.sub }, google: { googleSub: input.sub }, email: { email: input.sub } }[input.provider];
    try {
      user = await createUser(db, { ...ids, name, timezone: timezone(input.timezone) });
    } catch {
      // Two sign-ins racing for the same new account: the other one created it.
      user = await findUserByIdentity(db, input.provider, input.sub);
      if (!user) throw new Error("Could not create account");
    }
  }
  const token = await createSession(db, user.id);
  return { token, profile: toProfile(user), isNew };
}
