import { defineHandler } from "nitro";
import { noContent } from "nitro/h3";
import { bearerToken } from "../../lib/auth.ts";
import { db } from "../../lib/db.ts";
import { deleteSession } from "../../lib/users.ts";

/** Ends this device's session. */
export default defineHandler(async (event) => {
  const token = bearerToken(event);
  if (token) await deleteSession(await db(), token);
  return noContent();
});
