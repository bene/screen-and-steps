import { createTransport } from "nodemailer";
import { config } from "./config.ts";
import { fail } from "./errors.ts";

/** Sends the emails the server needs, which so far are sign-in codes. */
export interface Mailer {
  sendSignInCode(to: string, code: string): Promise<void>;
}

let smtp: { url: string; transport: ReturnType<typeof createTransport> } | undefined;

/** SMTP_URL's mailer. Without one, a development server logs the codes and production refuses. */
export function mailer(): Mailer {
  const url = config.smtpUrl;
  if (!url) {
    if (config.allowDevLogin) return logMailer;
    throw fail(503, "Email sign-in isn't set up on this server yet.", "email_not_configured");
  }
  if (smtp?.url !== url) smtp = { url, transport: createTransport(url) };
  const { transport } = smtp;
  return {
    async sendSignInCode(to, code) {
      try {
        await transport.sendMail({ from: config.mailFrom, to, ...signInCodeEmail(code) });
      } catch (error) {
        console.error("[mail] could not send a sign-in code:", (error as Error).message);
        throw fail(502, "We couldn't send the email. Try again in a moment.", "email_failed");
      }
    },
  };
}

const logMailer: Mailer = {
  async sendSignInCode(to, code) {
    console.info(`[mail] SMTP_URL isn't set; the sign-in code for ${to} is ${code}`);
  },
};

/**
 * The code goes first in the subject, so it shows in the notification and phones can offer to
 * fill it in.
 */
export function signInCodeEmail(code: string): { subject: string; text: string; html: string } {
  const text = [
    `Your Screen & Steps sign-in code is ${code}.`,
    "",
    "Enter it in the app to sign in. It works for 10 minutes.",
    "",
    "If you didn't ask for it, you can ignore this email. Nobody can sign in without the code.",
  ].join("\n");
  const html = `<!doctype html>
<html lang="en">
<body style="margin:0;padding:32px 16px;background:#E9ECE8;color:#13202D;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif">
  <div style="max-width:420px;margin:0 auto;background:#FAFBF9;border-radius:24px;padding:32px">
    <p style="margin:0 0 6px;font-size:14px;font-weight:600;color:#5A6571">Screen &amp; Steps</p>
    <h1 style="margin:0 0 22px;font-size:24px;line-height:1.2">Your sign-in code</h1>
    <p style="margin:0 0 22px;padding:16px 0 16px 10px;border-radius:16px;background:#DDE1DC;text-align:center;font-size:38px;font-weight:800;letter-spacing:10px;font-family:ui-monospace,Menlo,Consolas,monospace">${code}</p>
    <p style="margin:0 0 12px;font-size:15px;line-height:1.5">Enter it in the app to sign in. It works for 10 minutes.</p>
    <p style="margin:0;font-size:13px;line-height:1.5;color:#5A6571">If you didn't ask for it, you can ignore this email. Nobody can sign in without the code.</p>
  </div>
</body>
</html>`;
  return { subject: `${code} is your Screen & Steps code`, text, html };
}
