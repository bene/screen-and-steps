import { createHash } from "node:crypto";
import { createRemoteJWKSet, jwtVerify, type JWTVerifyGetKey } from "jose";
import { config } from "./config.ts";
import { fail } from "./errors.ts";

const GOOGLE_ISSUERS = ["https://accounts.google.com", "accounts.google.com"];
let googleKeys: JWTVerifyGetKey | undefined;

/**
 * Checks an ID token from Sign in with Google (Android Credential Manager) and returns the
 * account's stable ID. Like Sign in with Apple, the app puts the SHA-256 of a random nonce
 * into the request and sends the raw nonce along, so an intercepted token can't be replayed.
 */
export async function verifyGoogleIdentity(
  idToken: string,
  rawNonce: string,
  keys: JWTVerifyGetKey = (googleKeys ??= createRemoteJWKSet(new URL("https://www.googleapis.com/oauth2/v3/certs"))),
): Promise<{ sub: string; givenName?: string }> {
  const audiences = config.googleClientIds;
  if (audiences.length === 0) {
    throw fail(503, "Sign in with Google isn't set up on this server yet.", "google_not_configured");
  }
  try {
    const { payload } = await jwtVerify(idToken, keys, { issuer: GOOGLE_ISSUERS, audience: audiences });
    const expectedNonce = createHash("sha256").update(rawNonce).digest("hex");
    if (payload.nonce !== expectedNonce) throw new Error("nonce mismatch");
    if (!payload.sub) throw new Error("no subject");
    const givenName = typeof payload.given_name === "string" ? payload.given_name : undefined;
    return { sub: payload.sub, givenName };
  } catch (error) {
    console.warn("[auth] rejected Google ID token:", (error as Error).message);
    throw fail(401, "Google couldn't confirm your sign-in. Try again.", "google_rejected");
  }
}
