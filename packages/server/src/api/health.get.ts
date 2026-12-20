import { defineHandler } from "nitro";
import { db } from "../lib/db.ts";

/** For Dokploy's health check: answers once the database is open and migrated. */
export default defineHandler(async () => {
  const database = await db();
  await database.query("SELECT 1");
  return { ok: true, database: database.kind };
});
