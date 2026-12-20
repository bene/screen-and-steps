import { addDays, daysEnding, localDate } from "./dates.ts";
import type { Queryable } from "./db.ts";
import { dayScore, WEEK_DAYS } from "./score.ts";
import type { UserRow } from "./users.ts";
import type { ScreenScope } from "./validate.ts";

export interface DayStat {
  date: string;
  steps: number;
  screenMinutes: number | null;
  score: number;
}

export interface Totals {
  score: number;
  steps: number;
  /** Null when no day in the period had screen time tracked. */
  screenMinutes: number | null;
}

export interface BoardEntry {
  id: string;
  name: string;
  avatar: string;
  color: number;
  isMe: boolean;
  /** Their week score beats every one of their own friends. Shown to everyone who sees them. */
  crowned: boolean;
  screenScope: ScreenScope;
  friendCount: number;
  today: Totals;
  week: Totals;
  /** Competition ranking among this board's entries: ties share a rank (1, 2, 2, 4). */
  rank: { today: number; week: number };
  /** Their last 7 days in their own time zone, oldest first, today last. */
  days: DayStat[];
  updatedAt: string | null;
}

export interface Board {
  generatedAt: string;
  meId: string;
  entries: BoardEntry[];
}

interface DayRow {
  user_id: string;
  day: string;
  steps: number;
  screen_minutes: number | null;
  updated_at: string;
}

type PersonRow = Pick<UserRow, "id" | "name" | "avatar" | "color" | "timezone" | "screen_scope">;

/** Someone's last 7 days and what they add up to. */
function summarize(timezone: string, rows: DayRow[], now: Date) {
  const byDate = new Map(rows.map((row) => [row.day, row]));
  const today = localDate(timezone, now);
  const days: DayStat[] = daysEnding(today, WEEK_DAYS).map((date) => {
    const row = byDate.get(date);
    const steps = row?.steps ?? 0;
    const screenMinutes = row?.screen_minutes ?? null;
    return { date, steps, screenMinutes, score: dayScore(steps, screenMinutes) };
  });
  const tracked = days.filter((day) => day.screenMinutes !== null);
  const week: Totals = {
    score: days.reduce((sum, day) => sum + day.score, 0),
    steps: days.reduce((sum, day) => sum + day.steps, 0),
    screenMinutes: tracked.length ? tracked.reduce((sum, day) => sum + day.screenMinutes!, 0) : null,
  };
  const last = days[days.length - 1]!;
  const todayTotals: Totals = { score: last.score, steps: last.steps, screenMinutes: last.screenMinutes };
  const updatedAt = rows.reduce<string | null>((latest, row) => {
    const at = new Date(row.updated_at).toISOString();
    return !latest || at > latest ? at : latest;
  }, null);
  return { days, week, today: todayTotals, updatedAt };
}

function ranks(scores: number[]): number[] {
  return scores.map((score) => 1 + scores.filter((other) => other > score).length);
}

/**
 * The signed-in person and their friends, with today's and this week's scores. Crowns need
 * each friend's own friends too, so their scores are computed as well (but not returned).
 */
export async function buildBoard(db: Queryable, me: UserRow, now = new Date()): Promise<Board> {
  const friendRows = await db.query<{ friend_id: string }>("SELECT friend_id FROM friendships WHERE user_id = $1", [me.id]);
  const circle = [me.id, ...friendRows.map((row) => row.friend_id)];

  // Everyone the people on this board are friends with.
  const edges = await db.query<{ user_id: string; friend_id: string }>(
    "SELECT user_id, friend_id FROM friendships WHERE user_id = ANY($1::text[])",
    [circle],
  );
  const friendsOf = new Map<string, string[]>(circle.map((id) => [id, []]));
  for (const edge of edges) friendsOf.get(edge.user_id)!.push(edge.friend_id);
  const everyone = [...new Set([...circle, ...edges.map((edge) => edge.friend_id)])];

  const people = await db.query<PersonRow>(
    "SELECT id, name, avatar, color, timezone, screen_scope FROM users WHERE id = ANY($1::text[])",
    [everyone],
  );
  // Wide enough for every time zone's last 7 days.
  const since = addDays(localDate("UTC", now), -(WEEK_DAYS + 1));
  const dayRows = await db.query<DayRow>(
    `SELECT user_id, day::text AS day, steps, screen_minutes, updated_at
     FROM days WHERE user_id = ANY($1::text[]) AND day >= $2::date`,
    [everyone, since],
  );
  const rowsByUser = new Map<string, DayRow[]>();
  for (const row of dayRows) {
    const list = rowsByUser.get(row.user_id) ?? [];
    list.push(row);
    rowsByUser.set(row.user_id, list);
  }

  const personById = new Map(people.map((person) => [person.id, person]));
  const summaries = new Map(
    people.map((person) => [person.id, summarize(person.timezone, rowsByUser.get(person.id) ?? [], now)]),
  );
  const weekScore = (id: string) => summaries.get(id)?.week.score ?? 0;

  const members = circle.filter((id) => personById.has(id));
  const todayRanks = ranks(members.map((id) => summaries.get(id)!.today.score));
  const weekRanks = ranks(members.map((id) => summaries.get(id)!.week.score));

  const entries = members.map((id, index): BoardEntry => {
    const person = personById.get(id)!;
    const summary = summaries.get(id)!;
    const theirFriends = friendsOf.get(id) ?? [];
    const crowned = theirFriends.length > 0 && theirFriends.every((friend) => weekScore(friend) < summary.week.score);
    return {
      id,
      name: person.name,
      avatar: person.avatar,
      color: person.color,
      isMe: id === me.id,
      crowned,
      screenScope: person.screen_scope,
      friendCount: theirFriends.length,
      today: summary.today,
      week: summary.week,
      rank: { today: todayRanks[index]!, week: weekRanks[index]! },
      days: summary.days,
      updatedAt: summary.updatedAt,
    };
  });
  entries.sort((a, b) => a.rank.week - b.rank.week || a.name.localeCompare(b.name));

  return { generatedAt: now.toISOString(), meId: me.id, entries };
}
