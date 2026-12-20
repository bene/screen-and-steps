import { mkdir } from "node:fs/promises";
import { config } from "./config.ts";
import { migrate } from "./migrations.ts";

/** What queries need: PGlite and node-postgres both speak `$1` parameters and return rows. */
export interface Queryable {
  query<T = Record<string, unknown>>(sql: string, params?: unknown[]): Promise<T[]>;
  /** Runs several statements, without parameters. */
  exec(sql: string): Promise<void>;
}

export interface Database extends Queryable {
  readonly kind: "pglite" | "postgres";
  transaction<T>(fn: (tx: Queryable) => Promise<T>): Promise<T>;
  close(): Promise<void>;
}

export interface OpenOptions {
  /** A `postgres://` URL. Without one, PGlite. */
  url?: string;
  /** PGlite's data directory, or `memory://`. */
  dir?: string;
}

export async function openDatabase(options: OpenOptions = {}): Promise<Database> {
  const url = options.url ?? config.databaseUrl;
  if (url && /^postgres(ql)?:\/\//.test(url)) return openPostgres(url);
  return openPGlite(options.dir ?? config.pgliteDir);
}

async function openPGlite(dir: string): Promise<Database> {
  const { PGlite } = await import("@electric-sql/pglite");
  if (!dir.startsWith("memory://")) await mkdir(dir, { recursive: true });
  const pg = await PGlite.create(dir);
  return {
    kind: "pglite",
    async query(sql, params) {
      return (await pg.query<never>(sql, params)).rows;
    },
    async exec(sql) {
      await pg.exec(sql);
    },
    transaction(fn) {
      return pg.transaction((tx) =>
        fn({
          async query(sql, params) {
            return (await tx.query<never>(sql, params)).rows;
          },
          async exec(sql) {
            await tx.exec(sql);
          },
        }),
      );
    },
    close: () => pg.close(),
  };
}

async function openPostgres(url: string): Promise<Database> {
  const { default: pg } = await import("pg");
  const pool = new pg.Pool({ connectionString: url, max: Number(process.env.DATABASE_POOL_SIZE ?? 10) });
  // An idle client losing its connection must not take the server down with it.
  pool.on("error", (error) => console.error("[db] idle client error", error));
  return {
    kind: "postgres",
    async query(sql, params) {
      return (await pool.query(sql, params)).rows;
    },
    async exec(sql) {
      await pool.query(sql);
    },
    async transaction(fn) {
      const client = await pool.connect();
      try {
        await client.query("BEGIN");
        const result = await fn({
          async query(sql, params) {
            return (await client.query(sql, params)).rows;
          },
          async exec(sql) {
            await client.query(sql);
          },
        });
        await client.query("COMMIT");
        return result;
      } catch (error) {
        await client.query("ROLLBACK").catch(() => {});
        throw error;
      } finally {
        client.release();
      }
    },
    close: () => pool.end(),
  };
}

let shared: Promise<Database> | undefined;

/** The server's database, opened and migrated on first use. */
export function db(): Promise<Database> {
  shared ??= openDatabase()
    .then(async (database) => {
      await migrate(database);
      console.info(`[db] ready (${database.kind})`);
      return database;
    })
    .catch((error) => {
      // Let the next request try again instead of caching the failure.
      shared = undefined;
      throw error;
    });
  return shared;
}

export async function closeDatabase(): Promise<void> {
  const current = shared;
  shared = undefined;
  if (current) await (await current).close();
}

/** Postgres' unique_violation. */
export function isUniqueViolation(error: unknown): boolean {
  return typeof error === "object" && error !== null && (error as { code?: string }).code === "23505";
}
