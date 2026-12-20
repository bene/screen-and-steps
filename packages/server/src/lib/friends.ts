import type { Queryable } from "./db.ts";
import { badRequest, notFound } from "./errors.ts";
import { normalizeCode, type UserRow } from "./users.ts";

export const MAX_FRIENDS = 200;

/** The person a code belongs to, or a friendly error. */
export async function ownerOfCode(db: Queryable, input: string): Promise<UserRow> {
  const code = normalizeCode(input);
  if (!code) throw badRequest("Friend codes have 6 letters and numbers, like K7P-2QX.", "invalid_code");
  const [owner] = await db.query<UserRow>("SELECT * FROM users WHERE friend_code = $1", [code]);
  if (!owner) throw notFound("No one has that code. Check it with your friend and try again.", "unknown_code");
  return owner;
}

export async function areFriends(db: Queryable, a: string, b: string): Promise<boolean> {
  const rows = await db.query("SELECT 1 FROM friendships WHERE user_id = $1 AND friend_id = $2", [a, b]);
  return rows.length > 0;
}

/**
 * Makes the code's owner and `me` friends, both ways. Sharing a code is the owner's
 * consent, so there's no request to accept.
 */
export async function addFriendByCode(db: Queryable, me: UserRow, code: string): Promise<{ friend: UserRow; added: boolean }> {
  const friend = await ownerOfCode(db, code);
  if (friend.id === me.id) throw badRequest("That's your own code. Send it to a friend instead.", "own_code");
  if (await areFriends(db, me.id, friend.id)) return { friend, added: false };

  // The limit applies to both people.
  for (const id of [me.id, friend.id]) {
    const [row] = await db.query<{ count: number }>("SELECT count(*)::int AS count FROM friendships WHERE user_id = $1", [id]);
    if ((row?.count ?? 0) >= MAX_FRIENDS) {
      throw badRequest(
        id === me.id ? `You can have up to ${MAX_FRIENDS} friends.` : `${friend.name} already has ${MAX_FRIENDS} friends.`,
        "too_many_friends",
      );
    }
  }

  const rows = await db.query(
    `INSERT INTO friendships (user_id, friend_id) VALUES ($1, $2), ($2, $1)
     ON CONFLICT DO NOTHING RETURNING user_id`,
    [me.id, friend.id],
  );
  return { friend, added: rows.length > 0 };
}

/** Ends the friendship for both people. */
export async function removeFriend(db: Queryable, meId: string, friendId: string): Promise<boolean> {
  const rows = await db.query(
    `DELETE FROM friendships
     WHERE (user_id = $1 AND friend_id = $2) OR (user_id = $2 AND friend_id = $1)
     RETURNING user_id`,
    [meId, friendId],
  );
  return rows.length > 0;
}
