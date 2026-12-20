import { HTTPError } from "nitro/h3";

/** An error the app can show as is: `message` is written for the person using it. */
export function fail(status: number, message: string, code?: string): HTTPError {
  return new HTTPError({ status, message, data: code ? { code } : undefined });
}

export const badRequest = (message: string, code?: string) => fail(400, message, code);
export const unauthorized = () => fail(401, "Your session has ended. Sign in again.", "unauthorized");
export const notFound = (message: string, code?: string) => fail(404, message, code);
