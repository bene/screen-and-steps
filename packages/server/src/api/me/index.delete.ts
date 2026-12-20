import { defineHandler } from "nitro";
import { noContent } from "nitro/h3";
import { requireUser } from "../../lib/auth.ts";
import { db } from "../../lib/db.ts";
import { deleteUser } from "../../lib/users.ts";

/** Deletes the account and everything stored for it. */
export default defineHandler(async (event) => {
  const user = await requireUser(event);
  await deleteUser(await db(), user.id);
  return noContent();
});
