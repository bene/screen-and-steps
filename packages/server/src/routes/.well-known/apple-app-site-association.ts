import { defineHandler } from "nitro";
import { config } from "../../lib/config.ts";

/** Lets invite links open the app directly (Associated Domains: applinks:screenandsteps.bene.dev). */
export default defineHandler((event) => {
  event.res.headers.set("content-type", "application/json");
  return {
    applinks: {
      details: [{ appIDs: config.appleAppIds, components: [{ "/": "/add/*", comment: "Friend invites" }] }],
    },
  };
});
