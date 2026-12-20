import { defineHandler } from "nitro";
import { getRouterParam } from "nitro/h3";
import { clientAddress } from "../../lib/auth.ts";
import { config } from "../../lib/config.ts";
import { db } from "../../lib/db.ts";
import { htmlResponse, invitePage, missingInvitePage } from "../../lib/pages.ts";
import { rateLimit } from "../../lib/ratelimit.ts";
import { normalizeCode, type UserRow } from "../../lib/users.ts";

/**
 * A friend invite, https://screenandsteps.bene.dev/add/K7P2QX. With the app installed, the phone
 * opens the app instead (universal link on iOS, App Link on Android); without it, this page
 * explains and links to the stores.
 */
export default defineHandler(async (event) => {
  rateLimit(`invite:${clientAddress(event)}`, 120, 60 * 60_000);
  const code = normalizeCode(getRouterParam(event, "code") ?? "");
  const [owner] = code
    ? await (await db()).query<UserRow>("SELECT name, avatar, color FROM users WHERE friend_code = $1", [code])
    : [];
  if (!owner) return htmlResponse(missingInvitePage(), 404);
  return htmlResponse(invitePage(owner, code, { appStoreUrl: config.appStoreUrl, playStoreUrl: config.playStoreUrl }));
});
