import assert from "node:assert/strict";
import { test } from "node:test";
import { addDays, daysEnding, isDateString, localDate } from "../src/lib/dates.ts";
import { dayScore, screenPoints, stepPoints } from "../src/lib/score.ts";
import { normalizeCode } from "../src/lib/users.ts";
import { avatar, displayName } from "../src/lib/validate.ts";

test("steps earn a point per 100, up to 30,000 steps", () => {
  assert.equal(stepPoints(0), 0);
  assert.equal(stepPoints(99), 0);
  assert.equal(stepPoints(8_412), 84);
  assert.equal(stepPoints(30_000), 300);
  assert.equal(stepPoints(55_000), 300);
  assert.equal(stepPoints(-5), 0);
});

test("screen time is scored against a 4 hour par, a point per 3 minutes", () => {
  assert.equal(screenPoints(null), 0, "untracked counts as par");
  assert.equal(screenPoints(240), 0);
  assert.equal(screenPoints(0), 80);
  assert.equal(screenPoints(60), 60);
  assert.equal(screenPoints(420), -60);
  // Truncates toward zero on both sides, like Swift's Int division.
  assert.equal(screenPoints(238), 0);
  assert.equal(screenPoints(242), 0);
  assert.equal(screenPoints(243), -1);
});

test("an hour of screen time weighs as much as 2,000 steps", () => {
  assert.equal(dayScore(10_000, 240) - dayScore(10_000, 300), dayScore(10_000, 240) - dayScore(8_000, 240));
  assert.equal(dayScore(8_000, 180), 100);
  assert.equal(dayScore(3_000, 420), -30);
});

test("dates", () => {
  const now = new Date("2026-12-20T10:30:00Z");
  assert.equal(localDate("UTC", now), "2026-12-20");
  assert.equal(localDate("Pacific/Kiritimati", now), "2026-12-21"); // UTC+14
  assert.equal(localDate("Pacific/Pago_Pago", now), "2026-12-19"); // UTC−11
  assert.equal(localDate("Not/AZone", now), "2026-12-20");
  assert.equal(addDays("2026-03-01", -1), "2026-02-28");
  assert.equal(addDays("2026-12-31", 1), "2027-01-01");
  assert.deepEqual(daysEnding("2026-12-20", 3), ["2026-12-18", "2026-12-19", "2026-12-20"]);
  assert.ok(isDateString("2026-02-28"));
  assert.ok(!isDateString("2026-02-30"));
  assert.ok(!isDateString("20261220"));
});

test("friend codes are read forgivingly", () => {
  assert.equal(normalizeCode("k7p-2qx"), "K7P2QX");
  assert.equal(normalizeCode(" K7P 2QX "), "K7P2QX");
  assert.equal(normalizeCode("https://screenandsteps.bene.dev/add/K7P2QX"), "K7P2QX");
  assert.equal(normalizeCode("screenandsteps://add/k7p2qx"), "K7P2QX");
  assert.equal(normalizeCode("K7P2Q0"), "", "0 is not in the alphabet");
  assert.equal(normalizeCode("K7P2"), "");
});

test("names and avatars", () => {
  assert.equal(displayName("  Bene   K. "), "Bene K.");
  assert.throws(() => displayName("   "));
  assert.throws(() => displayName("x".repeat(25)));
  assert.equal(avatar("🦊"), "🦊");
  assert.equal(avatar("👩🏽‍💻"), "👩🏽‍💻");
  assert.throws(() => avatar("ab"));
  assert.throws(() => avatar("A"));
  assert.throws(() => avatar("🦊🐢"));
});
