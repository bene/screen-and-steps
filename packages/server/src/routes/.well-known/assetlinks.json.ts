import { defineHandler } from "nitro";
import { config } from "../../lib/config.ts";

/**
 * Lets invite links (https://screenandsteps.bene.dev/add/…) open the Android app directly.
 * Android checks the app's signing certificate against ANDROID_CERT_SHA256.
 */
export default defineHandler((event) => {
  event.res.headers.set("content-type", "application/json");
  const fingerprints = config.androidCertFingerprints;
  if (fingerprints.length === 0) return [];
  return [
    {
      relation: ["delegate_permission/common.handle_all_urls"],
      target: {
        namespace: "android_app",
        package_name: config.androidPackage,
        sha256_cert_fingerprints: fingerprints,
      },
    },
  ];
});
