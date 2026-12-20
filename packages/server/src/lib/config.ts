/** Settings from the environment, read when used so tests can change them. */
export const config = {
  /** `postgres://…` uses PostgreSQL. Unset, the server keeps its data in PGlite. */
  get databaseUrl(): string | undefined {
    const url = process.env.DATABASE_URL?.trim();
    return url ? url : undefined;
  },
  /** Where PGlite keeps its files; `memory://` keeps nothing. */
  get pgliteDir(): string {
    return process.env.PGLITE_DIR?.trim() || ".data/pglite";
  },
  /** Bundle IDs whose Sign in with Apple tokens are accepted. */
  get appleAudiences(): string[] {
    return (process.env.APPLE_BUNDLE_IDS ?? "dev.bene.Screen-And-Steps")
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
  },
  /** Team ID and bundle ID, for universal links to the app. */
  get appleAppIds(): string[] {
    return (process.env.APPLE_APP_IDS ?? "6X285H7J7E.dev.bene.Screen-And-Steps")
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
  },
  /** Lets `POST /api/auth/dev` create accounts without Apple. For local development only. */
  get allowDevLogin(): boolean {
    return process.env.ALLOW_DEV_LOGIN === "true";
  },
  get publicUrl(): string {
    return (process.env.PUBLIC_URL ?? "https://screenandsteps.bene.dev").replace(/\/$/, "");
  },
  /** Shown on invite pages when set. */
  get appStoreUrl(): string | undefined {
    return process.env.APP_STORE_URL?.trim() || undefined;
  },
};
