import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { requireUser } from "../../lib/auth.ts";
import { buildBoard } from "../../lib/board.ts";
import { db } from "../../lib/db.ts";
import { addFriendByCode } from "../../lib/friends.ts";
import { rateLimit } from "../../lib/ratelimit.ts";
import { object, requiredString } from "../../lib/validate.ts";

/** Adds the owner of a friend code. Answers with the updated leaderboard. */
export default defineHandler(async (event) => {
  const user = await requireUser(event);
  rateLimit(`code:${user.id}`, 40, 60 * 60_000);
  const code = requiredString(object(await readBody(event)), "code", { max: 200 });
  const database = await db();
  const { friend, added } = await addFriendByCode(database, user, code);
  if (added) event.res.status = 201;
  return { friendId: friend.id, added, board: await buildBoard(database, user) };
});
