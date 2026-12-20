import { defineHandler } from "nitro";
import { requireUser } from "../../lib/auth.ts";
import { db } from "../../lib/db.ts";
import { resetFriendCode, toProfile } from "../../lib/users.ts";

/** Replaces the friend code, so old invites stop working. Existing friends stay. */
export default defineHandler(async (event) => {
  const user = await requireUser(event);
  return { profile: toProfile(await resetFriendCode(await db(), user.id)) };
});
