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
    return list(process.env.APPLE_BUNDLE_IDS ?? "dev.bene.Screen-And-Steps");
  },
  /** Team ID and bundle ID, for universal links to the app. */
  get appleAppIds(): string[] {
    return list(process.env.APPLE_APP_IDS ?? "6X285H7J7E.dev.bene.Screen-And-Steps");
  },
  /**
   * OAuth client IDs whose Google ID tokens are accepted: the "Web application" client the
   * Android app names as its server client ID. Empty turns Sign in with Google off.
   */
  get googleClientIds(): string[] {
    return list(process.env.GOOGLE_CLIENT_IDS ?? "");
  },
  /** The Android app, for App Links (`/.well-known/assetlinks.json`). */
  get androidPackage(): string {
    return process.env.ANDROID_PACKAGE?.trim() || "dev.bene.screenandsteps";
  },
  /** SHA-256 fingerprints of the Android signing certificates, `AB:CD:…`, comma-separated. */
  get androidCertFingerprints(): string[] {
    return list(process.env.ANDROID_CERT_SHA256 ?? "");
  },
  /**
   * Where sign-in codes are sent from: `smtps://user:password@smtp.example.com:465`, or
   * `smtp://…:587` for STARTTLS. Unset turns email sign-in off (a server with ALLOW_DEV_LOGIN
   * writes the codes to its log instead).
   */
  get smtpUrl(): string | undefined {
    return process.env.SMTP_URL?.trim() || undefined;
  },
  /** The sender of sign-in emails, on a domain the SMTP provider may send for. */
  get mailFrom(): string {
    return process.env.MAIL_FROM?.trim() || "Screen & Steps <signin@screenandsteps.bene.dev>";
  },
  /** Lets `POST /api/auth/dev` create accounts without Apple or Google. For local development only. */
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
  get playStoreUrl(): string | undefined {
    return process.env.PLAY_STORE_URL?.trim() || undefined;
  },
};

function list(value: string): string[] {
  return value
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
}
