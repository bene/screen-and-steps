import { defineHandler } from "nitro";
import { getRouterParam } from "nitro/h3";
import { requireUser } from "../../lib/auth.ts";
import { buildBoard } from "../../lib/board.ts";
import { db } from "../../lib/db.ts";
import { removeFriend } from "../../lib/friends.ts";

/** Ends a friendship for both people. Answers with the updated leaderboard. */
export default defineHandler(async (event) => {
  const user = await requireUser(event);
  const database = await db();
  await removeFriend(database, user.id, getRouterParam(event, "id") ?? "");
  return buildBoard(database, user);
});
