import { defineHandler } from "nitro";
import { homePage, htmlResponse } from "../lib/pages.ts";

export default defineHandler(() => htmlResponse(homePage()));
