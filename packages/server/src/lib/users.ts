import { createHash, randomBytes, randomUUID } from "node:crypto";
import { isUniqueViolation, type Queryable } from "./db.ts";
import type { ScreenScope } from "./validate.ts";

export interface UserRow {
  id: string;
  apple_sub: string | null;
  google_sub: string | null;
  email: string | null;
  name: string;
  avatar: string;
  color: number;
  friend_code: string;
  timezone: string;
  screen_scope: ScreenScope;
}

/** What the app knows about the signed-in person. */
export interface Profile {
  id: string;
  name: string;
  avatar: string;
  color: number;
  friendCode: string;
  timezone: string;
  screenScope: ScreenScope;
}

/** Number of avatar colors the app offers (indices into its palette). */
export const PALETTE_SIZE = 8;
const STARTER_AVATARS = ["🦊", "🐢", "🦄", "🐙", "🐼", "🦁", "🐸", "🐧", "🦉", "🐝", "🐬", "🦒"];

export function toProfile(user: UserRow): Profile {
  return {
    id: user.id,
    name: user.name,
    avatar: user.avatar,
    color: user.color,
    friendCode: user.friend_code,
    timezone: user.timezone,
    screenScope: user.screen_scope,
  };
}

// MARK: Friend codes

/** No 0/O or 1/I, so a code read aloud or off a screen can't be mistyped. */
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
export const CODE_LENGTH = 6;

export function newFriendCode(): string {
  // 32 symbols divide 256 evenly, so masking keeps every symbol equally likely.
  const bytes = randomBytes(CODE_LENGTH);
  return Array.from(bytes, (b) => CODE_ALPHABET[b & 31]).join("");
}

/** Accepts "k7p-2qx", "K7P 2QX" or an invite link, and returns "K7P2QX" (or "" if it can't be a code). */
export function normalizeCode(input: string): string {
  const fromLink = input.match(/\/add\/([A-Za-z0-9-]+)/)?.[1] ?? input;
  const code = fromLink.toUpperCase().replace(/[\s-]/g, "");
  return code.length === CODE_LENGTH && [...code].every((c) => CODE_ALPHABET.includes(c)) ? code : "";
}

// MARK: Accounts

export async function createUser(
  db: Queryable,
  input: {
    appleSub?: string | null;
    googleSub?: string | null;
    email?: string | null;
    name: string;
    avatar?: string;
    color?: number;
    timezone?: string;
  },
): Promise<UserRow> {
  const avatar = input.avatar ?? STARTER_AVATARS[Math.floor(Math.random() * STARTER_AVATARS.length)]!;
  const color = input.color ?? Math.floor(Math.random() * PALETTE_SIZE);
  // A clash with an existing code is unlikely (1 in a billion per user); try again if it happens.
  for (let attempt = 0; ; attempt++) {
    try {
      const [user] = await db.query<UserRow>(
        `INSERT INTO users (id, apple_sub, google_sub, email, name, avatar, color, friend_code, timezone)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9) RETURNING *`,
        [
          randomUUID(),
          input.appleSub ?? null,
          input.googleSub ?? null,
          input.email ?? null,
          input.name,
          avatar,
          color,
          newFriendCode(),
          input.timezone ?? "UTC",
        ],
      );
      return user!;
    } catch (error) {
      // Only a clashing friend code is worth another try; a taken account ID is the caller's to handle.
      if (!isUniqueViolation(error) || attempt >= 4 || /apple_sub|google_sub|email/.test(String((error as Error).message))) {
        throw error;
      }
    }
  }
}

/** How someone proves who they are: an Apple or Google account, or an email address they confirmed. */
export type IdentityProvider = "apple" | "google" | "email";

const IDENTITY_COLUMNS: Record<IdentityProvider, string> = { apple: "apple_sub", google: "google_sub", email: "email" };

/** The account signed in with this Apple or Google account or email address, if there is one. */
export async function findUserByIdentity(
  db: Queryable,
  provider: IdentityProvider,
  sub: string,
): Promise<UserRow | undefined> {
  const [user] = await db.query<UserRow>(`SELECT * FROM users WHERE ${IDENTITY_COLUMNS[provider]} = $1`, [sub]);
  return user;
}

export function findUserByAppleSub(db: Queryable, sub: string): Promise<UserRow | undefined> {
  return findUserByIdentity(db, "apple", sub);
}

export async function updateUser(
  db: Queryable,
  id: string,
  patch: { name?: string; avatar?: string; color?: number; timezone?: string; screenScope?: ScreenScope },
): Promise<UserRow> {
  const [user] = await db.query<UserRow>(
    `UPDATE users SET
       name = COALESCE($2, name),
       avatar = COALESCE($3, avatar),
       color = COALESCE($4, color),
       timezone = COALESCE($5, timezone),
       screen_scope = COALESCE($6, screen_scope),
       updated_at = now()
     WHERE id = $1 RETURNING *`,
    [id, patch.name ?? null, patch.avatar ?? null, patch.color ?? null, patch.timezone ?? null, patch.screenScope ?? null],
  );
  return user!;
}

export async function resetFriendCode(db: Queryable, id: string): Promise<UserRow> {
  for (let attempt = 0; ; attempt++) {
    try {
      const [user] = await db.query<UserRow>(
        "UPDATE users SET friend_code = $2, updated_at = now() WHERE id = $1 RETURNING *",
        [id, newFriendCode()],
      );
      return user!;
    } catch (error) {
      if (!isUniqueViolation(error) || attempt >= 4) throw error;
    }
  }
}

/** Removes the account with its sessions, friendships and history. */
export async function deleteUser(db: Queryable, id: string): Promise<void> {
  await db.query("DELETE FROM users WHERE id = $1", [id]);
}

// MARK: Sessions

function hashToken(token: string): string {
  return createHash("sha256").update(token).digest("hex");
}

/** A new bearer token. Only its hash is stored. */
export async function createSession(db: Queryable, userId: string): Promise<string> {
  const token = randomBytes(32).toString("base64url");
  await db.query("INSERT INTO sessions (token_hash, user_id) VALUES ($1, $2)", [hashToken(token), userId]);
  return token;
}

export async function userForToken(db: Queryable, token: string): Promise<UserRow | undefined> {
  const [user] = await db.query<UserRow>(
    "SELECT u.* FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = $1",
    [hashToken(token)],
  );
  return user;
}

export async function deleteSession(db: Queryable, token: string): Promise<void> {
  await db.query("DELETE FROM sessions WHERE token_hash = $1", [hashToken(token)]);
}
