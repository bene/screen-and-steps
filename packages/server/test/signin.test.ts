import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { after, afterEach, before, test } from "node:test";
import { createLocalJWKSet, exportJWK, generateKeyPair, SignJWT } from "jose";
import { type Database, openDatabase } from "../src/lib/db.ts";
import { verifyGoogleIdentity } from "../src/lib/google.ts";
import { migrate } from "../src/lib/migrations.ts";
import { PLACEHOLDER_NAME, signIn } from "../src/lib/signin.ts";
import { userForToken } from "../src/lib/users.ts";

let db: Database;

before(async () => {
  db = await openDatabase({ url: "", dir: "memory://" });
  await migrate(db);
});

after(async () => {
  await db.close();
});

afterEach(() => {
  delete process.env.GOOGLE_CLIENT_IDS;
});

test("signing in again finds the same account; Apple and Google accounts are separate", async () => {
  const first = await signIn(db, { provider: "google", sub: "g-1", name: "Robin", timezone: "Europe/Berlin" });
  assert.equal(first.isNew, true);
  assert.equal(first.profile.name, "Robin");
  assert.equal(first.profile.timezone, "Europe/Berlin");

  const again = await signIn(db, { provider: "google", sub: "g-1", name: "Someone else" });
  assert.equal(again.isNew, false);
  assert.equal(again.profile.id, first.profile.id);
  assert.equal(again.profile.name, "Robin", "a returning sign-in doesn't rename the account");
  assert.notEqual(again.token, first.token);
  assert.equal((await userForToken(db, again.token))?.id, first.profile.id);

  const apple = await signIn(db, { provider: "apple", sub: "g-1" });
  assert.equal(apple.isNew, true, "the same ID from another provider is another person");
  assert.notEqual(apple.profile.id, first.profile.id);
  assert.equal(apple.profile.name, PLACEHOLDER_NAME, "no name shared: the app asks for one");
});

test("Sign in with Google tokens are checked for issuer, audience and nonce", async () => {
  const { publicKey, privateKey } = await generateKeyPair("RS256");
  const jwk = { ...(await exportJWK(publicKey)), kid: "test", alg: "RS256" };
  const keys = createLocalJWKSet({ keys: [jwk] });
  const clientId = "1234-web.apps.googleusercontent.com";
  const sign = (claims: { aud?: string; nonce?: string; iss?: string }) =>
    new SignJWT({ nonce: claims.nonce, given_name: "Robin" })
      .setProtectedHeader({ alg: "RS256", kid: "test" })
      .setIssuer(claims.iss ?? "https://accounts.google.com")
      .setAudience(claims.aud ?? clientId)
      .setSubject("1098765")
      .setIssuedAt()
      .setExpirationTime("5m")
      .sign(privateKey);
  const nonce = "raw-nonce";
  const hashed = createHash("sha256").update(nonce).digest("hex");

  await assert.rejects(verifyGoogleIdentity(await sign({ nonce: hashed }), nonce, keys), /isn't set up/);

  process.env.GOOGLE_CLIENT_IDS = `other-client, ${clientId}`;
  assert.deepEqual(await verifyGoogleIdentity(await sign({ nonce: hashed }), nonce, keys), {
    sub: "1098765",
    givenName: "Robin",
  });
  assert.deepEqual(await verifyGoogleIdentity(await sign({ nonce: hashed, iss: "accounts.google.com" }), nonce, keys), {
    sub: "1098765",
    givenName: "Robin",
  });
  await assert.rejects(verifyGoogleIdentity(await sign({ nonce: hashed }), "other", keys), /couldn't confirm/);
  await assert.rejects(verifyGoogleIdentity(await sign({ nonce: hashed, aud: "someone-else" }), nonce, keys));
  await assert.rejects(verifyGoogleIdentity(await sign({ nonce: hashed, iss: "https://evil.example" }), nonce, keys));
});
