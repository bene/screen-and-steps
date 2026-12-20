import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { requireUser } from "../../lib/auth.ts";
import { db } from "../../lib/db.ts";
import { PALETTE_SIZE, toProfile, updateUser } from "../../lib/users.ts";
import { avatar, displayName, object, optionalInt, optionalString } from "../../lib/validate.ts";

/** Changes the name, avatar or color friends see. */
export default defineHandler(async (event) => {
  const user = await requireUser(event);
  const body = object(await readBody(event));
  const name = optionalString(body, "name", { max: 100 });
  const emoji = optionalString(body, "avatar", { max: 32 });
  const updated = await updateUser(await db(), user.id, {
    name: name === undefined ? undefined : displayName(name),
    avatar: emoji === undefined ? undefined : avatar(emoji),
    color: optionalInt(body, "color", 0, PALETTE_SIZE - 1),
  });
  return { profile: toProfile(updated) };
});
