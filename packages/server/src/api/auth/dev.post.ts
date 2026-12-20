import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { config } from "../../lib/config.ts";
import { db } from "../../lib/db.ts";
import { fail } from "../../lib/errors.ts";
import { createSession, createUser, toProfile } from "../../lib/users.ts";
import { displayName, optionalString, timezone } from "../../lib/validate.ts";

/** Creates an account without Apple or Google, for simulators, emulators and local testing. Off unless ALLOW_DEV_LOGIN=true. */
export default defineHandler(async (event) => {
  if (!config.allowDevLogin) throw fail(403, "Developer sign-in is turned off on this server.", "dev_login_disabled");
  const body = ((await readBody(event)) ?? {}) as Record<string, unknown>;
  const database = await db();
  const user = await createUser(database, {
    name: displayName(optionalString(body, "name") || "Tester"),
    timezone: timezone(optionalString(body, "timezone")),
  });
  const token = await createSession(database, user.id);
  return { token, profile: toProfile(user), isNew: true };
});
