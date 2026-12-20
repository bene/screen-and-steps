import type { Database } from "./db.ts";

/** Append only: each entry runs once, in order, inside a transaction. */
const migrations: string[] = [
  /* 1: accounts, friends and daily numbers */ `
  CREATE TABLE users (
    id text PRIMARY KEY,
    apple_sub text UNIQUE,
    name text NOT NULL,
    avatar text NOT NULL,
    color integer NOT NULL DEFAULT 0,
    friend_code text NOT NULL UNIQUE,
    timezone text NOT NULL DEFAULT 'UTC',
    screen_scope text NOT NULL DEFAULT 'off',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
  );

  CREATE TABLE sessions (
    token_hash text PRIMARY KEY,
    user_id text NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now()
  );
  CREATE INDEX sessions_user_idx ON sessions(user_id);

  -- One row per direction, so "my friends" is a single index lookup.
  CREATE TABLE friendships (
    user_id text NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    friend_id text NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, friend_id),
    CHECK (user_id <> friend_id)
  );
  CREATE INDEX friendships_friend_idx ON friendships(friend_id);

  -- A user's day, in their own time zone. screen_minutes is null when not tracked.
  CREATE TABLE days (
    user_id text NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    day date NOT NULL,
    steps integer NOT NULL DEFAULT 0,
    screen_minutes integer,
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, day)
  );
  `,
  /* 2: Sign in with Google, for the Android app */ `
  ALTER TABLE users ADD COLUMN google_sub text UNIQUE;
  `,
  /* 3: sign in with an emailed code, on either platform */ `
  ALTER TABLE users ADD COLUMN email text UNIQUE;

  -- The code waiting for each address. Only a hash is kept, and it's deleted once used.
  CREATE TABLE email_codes (
    email text PRIMARY KEY,
    code_hash text NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
  );
  `,
];

export async function migrate(database: Database): Promise<void> {
  await database.exec(`
    CREATE TABLE IF NOT EXISTS schema_migrations (
      version integer PRIMARY KEY,
      applied_at timestamptz NOT NULL DEFAULT now()
    )
  `);
  await database.transaction(async (tx) => {
    // Two servers starting together against one Postgres must not both migrate.
    await tx.query("SELECT pg_advisory_xact_lock(727274)");
    const rows = await tx.query<{ version: number }>("SELECT version FROM schema_migrations");
    const applied = new Set(rows.map((row) => row.version));
    for (const [index, sql] of migrations.entries()) {
      const version = index + 1;
      if (applied.has(version)) continue;
      await tx.exec(sql);
      await tx.query("INSERT INTO schema_migrations (version) VALUES ($1)", [version]);
      console.info(`[db] applied migration ${version}`);
    }
  });
}
