import { defineHandler } from "nitro";
import { requireUser } from "../../lib/auth.ts";
import { toProfile } from "../../lib/users.ts";

export default defineHandler(async (event) => {
  return { profile: toProfile(await requireUser(event)) };
});
