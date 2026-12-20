import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { test } from "node:test";
import { PGlite } from "@electric-sql/pglite";
import { PGLiteSocketServer } from "@electric-sql/pglite-socket";
import { createLocalJWKSet, exportJWK, generateKeyPair, SignJWT } from "jose";
import { verifyAppleIdentity } from "../src/lib/apple.ts";
import { buildBoard } from "../src/lib/board.ts";
import { saveDays } from "../src/lib/days.ts";
import { openDatabase } from "../src/lib/db.ts";
import { addFriendByCode } from "../src/lib/friends.ts";
import { migrate } from "../src/lib/migrations.ts";
import { createUser } from "../src/lib/users.ts";

test("the PostgreSQL adapter works over the wire protocol", async () => {
  // PGlite behind a socket speaks the real Postgres protocol, so this runs the `pg` code path.
  const pglite = await PGlite.create("memory://");
  const server = new PGLiteSocketServer({ db: pglite, port: 0, host: "127.0.0.1", maxConnections: 4 });
  await server.start();
  const port = server.getServerConn().split(":").at(-1);
  const db = await openDatabase({ url: `postgres://postgres:postgres@127.0.0.1:${port}/postgres` });
  try {
    assert.equal(db.kind, "postgres");
    await migrate(db);
    await migrate(db);
    const a = await createUser(db, { name: "A" });
    const b = await createUser(db, { name: "B" });
    await addFriendByCode(db, a, b.friend_code);
    await saveDays(db, b.id, { days: [{ date: new Date().toISOString().slice(0, 10), steps: 4_200, screenMinutes: 60 }] });
    const board = await buildBoard(db, a);
    assert.deepEqual(board.entries.map((entry) => entry.name).sort(), ["A", "B"]);

    await assert.rejects(
      db.transaction(async (tx) => {
        await tx.query("UPDATE users SET name = 'Changed' WHERE id = $1", [a.id]);
        throw new Error("roll back");
      }),
      /roll back/,
    );
    const [row] = await db.query<{ name: string }>("SELECT name FROM users WHERE id = $1", [a.id]);
    assert.equal(row!.name, "A", "the transaction rolled back");
  } finally {
    await db.close();
    await server.stop();
    await pglite.close();
  }
});

test("Sign in with Apple tokens are checked for issuer, audience and nonce", async () => {
  const { publicKey, privateKey } = await generateKeyPair("RS256");
  const jwk = { ...(await exportJWK(publicKey)), kid: "test", alg: "RS256" };
  const keys = createLocalJWKSet({ keys: [jwk] });
  const sign = (claims: { aud?: string; nonce?: string; iss?: string }) =>
    new SignJWT({ nonce: claims.nonce })
      .setProtectedHeader({ alg: "RS256", kid: "test" })
      .setIssuer(claims.iss ?? "https://appleid.apple.com")
      .setAudience(claims.aud ?? "dev.bene.Screen-And-Steps")
      .setSubject("001234.abcd")
      .setIssuedAt()
      .setExpirationTime("5m")
      .sign(privateKey);
  const nonce = "raw-nonce";
  const hashed = createHash("sha256").update(nonce).digest("hex");

  assert.deepEqual(await verifyAppleIdentity(await sign({ nonce: hashed }), nonce, keys), { sub: "001234.abcd" });
  await assert.rejects(verifyAppleIdentity(await sign({ nonce: hashed }), "other", keys), /couldn't confirm/);
  await assert.rejects(verifyAppleIdentity(await sign({ nonce: hashed, aud: "com.example" }), nonce, keys));
  await assert.rejects(verifyAppleIdentity(await sign({ nonce: hashed, iss: "https://evil.example" }), nonce, keys));
});
