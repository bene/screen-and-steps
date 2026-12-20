import { badRequest } from "./errors.ts";

export type Json = Record<string, unknown>;

export function object(value: unknown): Json {
  if (typeof value !== "object" || value === null || Array.isArray(value)) throw badRequest("Expected a JSON object.");
  return value as Json;
}

export function optionalString(body: Json, key: string, { max = 200 } = {}): string | undefined {
  const value = body[key];
  if (value === undefined || value === null) return undefined;
  if (typeof value !== "string") throw badRequest(`${key} must be text.`);
  if (value.length > max) throw badRequest(`${key} is too long.`);
  return value;
}

export function requiredString(body: Json, key: string, options?: { max?: number }): string {
  const value = optionalString(body, key, options);
  if (!value) throw badRequest(`${key} is missing.`);
  return value;
}

export function optionalInt(body: Json, key: string, min: number, max: number): number | undefined {
  const value = body[key];
  if (value === undefined || value === null) return undefined;
  if (typeof value !== "number" || !Number.isInteger(value) || value < min || value > max) {
    throw badRequest(`${key} must be a whole number from ${min} to ${max}.`);
  }
  return value;
}

/** A display name: trimmed, single spaced, 1 to 24 characters. */
export function displayName(value: string): string {
  const name = value.normalize("NFC").replace(/\s+/g, " ").trim();
  if (!name) throw badRequest("Pick a name your friends will recognize.", "invalid_name");
  if ([...name].length > 24) throw badRequest("Keep your name to 24 characters.", "invalid_name");
  return name;
}

/** One emoji (a single grapheme of at most 16 code units). */
export function avatar(value: string): string {
  const trimmed = value.trim();
  const graphemes = [...new Intl.Segmenter(undefined, { granularity: "grapheme" }).segment(trimmed)];
  if (graphemes.length !== 1 || trimmed.length > 16 || /^[\p{L}\p{N}\p{P}\s]$/u.test(trimmed)) {
    throw badRequest("Your avatar must be a single emoji.", "invalid_avatar");
  }
  return trimmed;
}

/** An IANA zone name the runtime knows, or undefined. */
export function timezone(value: string | undefined): string | undefined {
  if (!value) return undefined;
  try {
    new Intl.DateTimeFormat("en-US", { timeZone: value });
    return value;
  } catch {
    return undefined;
  }
}

export const SCREEN_SCOPES = ["all", "some", "off"] as const;
export type ScreenScope = (typeof SCREEN_SCOPES)[number];

export function screenScope(value: unknown): ScreenScope | undefined {
  return SCREEN_SCOPES.includes(value as ScreenScope) ? (value as ScreenScope) : undefined;
}
