import { definePlugin } from "nitro";
import { closeDatabase, db } from "../lib/db.ts";

/** Opens and migrates the database at startup, and closes it cleanly on shutdown (PGlite flushes then). */
export default definePlugin((nitroApp) => {
  db().catch((error) => console.error("[db] could not open the database:", error));
  nitroApp.hooks.hook("close", async () => {
    await closeDatabase();
  });
});
