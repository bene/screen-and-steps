import type { H3Event } from "nitro/h3";
import { db } from "./db.ts";
import { unauthorized } from "./errors.ts";
import { userForToken, type UserRow } from "./users.ts";

export function bearerToken(event: H3Event): string | undefined {
  return event.req.headers.get("authorization")?.match(/^Bearer\s+(\S+)$/i)?.[1];
}

/** The signed-in user, or a 401 the app answers by signing out. */
export async function requireUser(event: H3Event): Promise<UserRow> {
  const token = bearerToken(event);
  if (!token) throw unauthorized();
  const user = await userForToken(await db(), token);
  if (!user) throw unauthorized();
  return user;
}

/** The caller's address, for rate limits. Behind Dokploy's Traefik it's the first forwarded hop. */
export function clientAddress(event: H3Event): string {
  const forwarded = event.req.headers.get("x-forwarded-for")?.split(",")[0]?.trim();
  return forwarded || event.req.headers.get("x-real-ip") || "unknown";
}
