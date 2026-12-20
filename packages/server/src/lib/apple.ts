import { createHash } from "node:crypto";
import { createRemoteJWKSet, jwtVerify, type JWTVerifyGetKey } from "jose";
import { config } from "./config.ts";
import { fail } from "./errors.ts";

const APPLE_ISSUER = "https://appleid.apple.com";
let appleKeys: JWTVerifyGetKey | undefined;

/**
 * Checks an identity token from Sign in with Apple and returns the account's stable ID.
 * The app hashes a random nonce into the request and sends the raw nonce along, so a
 * token can't be replayed by someone who only intercepted the token.
 */
export async function verifyAppleIdentity(
  identityToken: string,
  rawNonce: string,
  keys: JWTVerifyGetKey = (appleKeys ??= createRemoteJWKSet(new URL(`${APPLE_ISSUER}/auth/keys`))),
): Promise<{ sub: string }> {
  try {
    const { payload } = await jwtVerify(identityToken, keys, {
      issuer: APPLE_ISSUER,
      audience: config.appleAudiences,
    });
    const expectedNonce = createHash("sha256").update(rawNonce).digest("hex");
    if (payload.nonce !== expectedNonce) throw new Error("nonce mismatch");
    if (!payload.sub) throw new Error("no subject");
    return { sub: payload.sub };
  } catch (error) {
    console.warn("[auth] rejected Apple identity token:", (error as Error).message);
    throw fail(401, "Apple couldn't confirm your sign-in. Try again.", "apple_rejected");
  }
}
