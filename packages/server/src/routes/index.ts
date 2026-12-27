import { defineHandler } from "nitro";
import { config } from "../lib/config.ts";
import { homePage, htmlResponse } from "../lib/pages.ts";

export default defineHandler(() => htmlResponse(homePage({ appStoreUrl: config.appStoreUrl, playStoreUrl: config.playStoreUrl })));
