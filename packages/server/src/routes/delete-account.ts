import { defineHandler } from "nitro";
import { config } from "../lib/config.ts";
import { deleteAccountPage, htmlResponse } from "../lib/pages.ts";

/** How to delete an account, for Google Play's data safety form. */
export default defineHandler(() => htmlResponse(deleteAccountPage({ name: config.publisherName, email: config.contactEmail })));
