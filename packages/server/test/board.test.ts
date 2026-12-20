import assert from "node:assert/strict";
import { after, before, beforeEach, test } from "node:test";
import { buildBoard } from "../src/lib/board.ts";
import { addDays, localDate } from "../src/lib/dates.ts";
import { parseDaysUpload, saveDays } from "../src/lib/days.ts";
import { type Database, openDatabase } from "../src/lib/db.ts";
import { addFriendByCode, removeFriend } from "../src/lib/friends.ts";
import { migrate } from "../src/lib/migrations.ts";
import { createUser, type UserRow } from "../src/lib/users.ts";

// 10:30 UTC: already Dec 21 at UTC+14, still Dec 19 at UTC−11.
const NOW = new Date("2026-12-20T10:30:00Z");
const TODAY = localDate("UTC", NOW);
let db: Database;

before(async () => {
  db = await openDatabase({ url: "", dir: "memory://" });
  await migrate(db);
  await migrate(db); // a second run changes nothing
});

after(async () => {
  await db.close();
});

beforeEach(async () => {
  await db.exec("DELETE FROM users");
});

async function person(name: string, timezone = "UTC"): Promise<UserRow> {
  return createUser(db, { name, timezone });
}

/** Gives someone a week score of exactly `points`, as steps spread over the week (300 a day at most). */
async function weekScore(user: UserRow, points: number) {
  const today = localDate(user.timezone, NOW);
  const days = [];
  for (let i = 0, left = points; left > 0; i++, left -= 300) {
    days.push({ date: addDays(today, -i), steps: Math.min(left, 300) * 100, screenMinutes: null });
  }
  assert.ok(days.length <= 7);
  await saveDays(db, user.id, { days });
}

async function befriend(a: UserRow, b: UserRow) {
  const { added } = await addFriendByCode(db, a, b.friend_code);
  assert.ok(added);
}

test("the board scores today and the last 7 days", async () => {
  const me = await person("Me");
  await saveDays(db, me.id, {
    days: [
      { date: TODAY, steps: 8_000, screenMinutes: 180 }, // 80 + 20
      { date: addDays(TODAY, -1), steps: 12_000, screenMinutes: 300 }, // 120 - 20
      { date: addDays(TODAY, -6), steps: 1_000, screenMinutes: null }, // 10
      { date: addDays(TODAY, -7), steps: 50_000, screenMinutes: 0 }, // outside the week
    ],
  });
  const board = await buildBoard(db, me, NOW);
  assert.equal(board.entries.length, 1);
  const [entry] = board.entries;
  assert.equal(entry!.isMe, true);
  assert.deepEqual(entry!.today, { score: 100, steps: 8_000, screenMinutes: 180 });
  assert.deepEqual(entry!.week, { score: 210, steps: 21_000, screenMinutes: 480 });
  assert.equal(entry!.days.length, 7);
  assert.equal(entry!.days.at(-1)!.date, TODAY);
  assert.equal(entry!.crowned, false, "no friends, no crown");
});

test("higher readings win within a day", async () => {
  const me = await person("Me");
  const save = (steps: number, screenMinutes: number | null) =>
    saveDays(db, me.id, { days: [{ date: TODAY, steps, screenMinutes }] });
  await save(5_000, null);
  await save(4_000, 30);
  await save(4_500, null);
  await save(4_500, 20);
  const [row] = await db.query<{ steps: number; screen_minutes: number }>("SELECT steps, screen_minutes FROM days");
  assert.deepEqual(row, { steps: 5_000, screen_minutes: 30 });
});

test("friends are mutual and codes can't be your own", async () => {
  const a = await person("A");
  const b = await person("B");
  await befriend(a, b);
  const again = await addFriendByCode(db, b, a.friend_code);
  assert.equal(again.added, false, "already friends from the other side");
  await assert.rejects(addFriendByCode(db, a, a.friend_code), /your own code/);
  await assert.rejects(addFriendByCode(db, a, "ZZZZZZ"), /No one has that code/);
  await assert.rejects(addFriendByCode(db, a, "nope"), /6 letters/);

  assert.equal((await buildBoard(db, b, NOW)).entries.length, 2);
  assert.ok(await removeFriend(db, b.id, a.id));
  assert.equal((await buildBoard(db, a, NOW)).entries.length, 1);
});

test("crowns go to whoever beats all of their own friends", async () => {
  // A — B — D, and A — C. A's board shows A, B and C; B's crown depends on D, whom A doesn't know.
  const [a, b, c, d] = await Promise.all(["A", "B", "C", "D"].map((name) => person(name)));
  await befriend(a!, b!);
  await befriend(a!, c!);
  await befriend(b!, d!);
  await weekScore(a!, 500);
  await weekScore(b!, 600);
  await weekScore(c!, 300);
  await weekScore(d!, 700);

  const crowns = async () =>
    Object.fromEntries((await buildBoard(db, a!, NOW)).entries.map((entry) => [entry.name, entry.crowned]));

  assert.deepEqual(await crowns(), { A: false, B: false, C: false }, "D outscores B");

  await db.query("DELETE FROM days WHERE user_id = $1", [d!.id]);
  await weekScore(d!, 550);
  assert.deepEqual(await crowns(), { A: false, B: true, C: false }, "B now leads A and D");

  // C leads their only friend, A, while B leads theirs: two crowns at once.
  await db.query("DELETE FROM days WHERE user_id = $1", [c!.id]);
  await weekScore(c!, 900);
  assert.deepEqual(await crowns(), { A: false, B: true, C: true });

  const board = await buildBoard(db, a!, NOW);
  assert.deepEqual(
    board.entries.map((entry) => [entry.name, entry.rank.week]),
    [["C", 1], ["B", 2], ["A", 3]],
  );
});

test("a tie for the lead is no crown", async () => {
  const a = await person("A");
  const b = await person("B");
  await befriend(a, b);
  await weekScore(a, 400);
  await weekScore(b, 400);
  const board = await buildBoard(db, a, NOW);
  assert.ok(board.entries.every((entry) => !entry.crowned));
  assert.ok(board.entries.every((entry) => entry.rank.week === 1), "ties share a rank");
});

test("each person's week is in their own time zone", async () => {
  const east = await person("East", "Pacific/Kiritimati"); // already 2026-12-21
  const west = await person("West", "Pacific/Pago_Pago"); // still 2026-12-19
  await befriend(east, west);
  await saveDays(db, east.id, { days: [{ date: "2026-12-21", steps: 1_000, screenMinutes: null }] });
  await saveDays(db, west.id, { days: [{ date: "2026-12-19", steps: 2_000, screenMinutes: null }] });
  const board = await buildBoard(db, east, NOW);
  const byName = Object.fromEntries(board.entries.map((entry) => [entry.name, entry]));
  assert.equal(byName.East!.today.steps, 1_000);
  assert.equal(byName.East!.days.at(-1)!.date, "2026-12-21");
  assert.equal(byName.West!.today.steps, 2_000);
  assert.equal(byName.West!.days.at(-1)!.date, "2026-12-19");
});

test("uploads are validated", () => {
  const parse = (days: unknown) => parseDaysUpload({ days }, NOW);
  assert.equal(parse([{ date: TODAY, steps: 10, screenMinutes: null }]).days.length, 1);
  assert.equal(parse([{ date: TODAY, steps: 10 }]).days[0]!.screenMinutes, null);
  assert.throws(() => parse([{ date: "2026-02-30", steps: 1 }]), /recent date/);
  assert.throws(() => parse([{ date: addDays(TODAY, 2), steps: 1 }]), /recent date/);
  assert.throws(() => parse([{ date: TODAY, steps: 1.5 }]), /whole number/);
  assert.throws(() => parse([{ date: TODAY, steps: 1, screenMinutes: 1441 }]), /minutes/);
  assert.throws(() => parse([{ date: TODAY, steps: 1 }, { date: TODAY, steps: 2 }]), /twice/);
  assert.throws(() => parse("x"), /list/);
  const upload = parseDaysUpload({ days: [], timezone: "Europe/Berlin", screenScope: "all" }, NOW);
  assert.equal(upload.timezone, "Europe/Berlin");
  assert.equal(upload.screenScope, "all");
  assert.equal(parseDaysUpload({ days: [], timezone: "Mars/Olympus", screenScope: "lots" }, NOW).timezone, undefined);
});

test("deleting an account removes its friendships and days", async () => {
  const a = await person("A");
  const b = await person("B");
  await befriend(a, b);
  await weekScore(b, 100);
  await db.query("DELETE FROM users WHERE id = $1", [b.id]);
  assert.equal((await buildBoard(db, a, NOW)).entries.length, 1);
  const [{ count } = { count: -1 }] = await db.query<{ count: number }>("SELECT count(*)::int AS count FROM days");
  assert.equal(count, 0);
});

test("parseDaysUpload keeps the scope and zone optional", () => {
  const upload = parseDaysUpload({ days: [] }, NOW);
  assert.equal(upload.timezone, undefined);
  assert.equal(upload.screenScope, undefined);
});
