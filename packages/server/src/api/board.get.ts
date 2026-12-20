import { defineHandler } from "nitro";
import { requireUser } from "../lib/auth.ts";
import { buildBoard } from "../lib/board.ts";
import { db } from "../lib/db.ts";

/** You and your friends: today, the last 7 days, and who wears a crown. */
export default defineHandler(async (event) => {
  const user = await requireUser(event);
  return buildBoard(await db(), user);
});
