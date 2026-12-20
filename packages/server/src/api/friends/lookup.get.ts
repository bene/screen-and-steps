import { defineHandler } from "nitro";
import { getQuery } from "nitro/h3";
import { requireUser } from "../../lib/auth.ts";
import { db } from "../../lib/db.ts";
import { areFriends, ownerOfCode } from "../../lib/friends.ts";
import { rateLimit } from "../../lib/ratelimit.ts";

/** Who a code belongs to, so the app can ask "Add Alex?" before adding. */
export default defineHandler(async (event) => {
  const user = await requireUser(event);
  rateLimit(`code:${user.id}`, 40, 60 * 60_000);
  const code = String(getQuery(event).code ?? "");
  const database = await db();
  const owner = await ownerOfCode(database, code);
  return {
    id: owner.id,
    name: owner.name,
    avatar: owner.avatar,
    color: owner.color,
    isSelf: owner.id === user.id,
    isFriend: owner.id !== user.id && (await areFriends(database, user.id, owner.id)),
  };
});
