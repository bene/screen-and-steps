import { defineHandler } from "nitro";
import { config } from "../lib/config.ts";
import { htmlResponse, privacyPage } from "../lib/pages.ts";

/** The privacy policy, linked from the apps and both store listings. */
export default defineHandler(() => htmlResponse(privacyPage({ name: config.publisherName, email: config.contactEmail })));
