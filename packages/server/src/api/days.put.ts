import { defineHandler } from "nitro";
import { readBody } from "nitro/h3";
import { requireUser } from "../lib/auth.ts";
import { buildBoard } from "../lib/board.ts";
import { parseDaysUpload, saveDays } from "../lib/days.ts";
import { db } from "../lib/db.ts";
import { object } from "../lib/validate.ts";

/** Saves steps and screen time for recent days and answers with the fresh leaderboard. */
export default defineHandler(async (event) => {
  const user = await requireUser(event);
  const upload = parseDaysUpload(object(await readBody(event)));
  const database = await db();
  await saveDays(database, user.id, upload);
  const fresh = { ...user, timezone: upload.timezone ?? user.timezone, screen_scope: upload.screenScope ?? user.screen_scope };
  return buildBoard(database, fresh);
});
