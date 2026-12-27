import assert from "node:assert/strict";
import { test } from "node:test";
import { deleteAccountPage, homePage, privacyPage } from "../src/lib/pages.ts";

test("the legal pages name the publisher and contact, escaped", () => {
  const publisher = { name: "Robin <& Co>", email: "help@example.com" };
  const privacy = privacyPage(publisher);
  assert.match(privacy, /run by Robin &#60;&#38; Co&#62;/);
  assert.match(privacy, /mailto:help@example\.com/);
  assert.match(privacy, /Health Connect Permissions policy/);
  assert.match(deleteAccountPage(publisher), /mailto:help@example\.com/);
});

test("without a contact address they point to the store listing", () => {
  for (const html of [privacyPage(), deleteAccountPage()]) {
    assert.match(html, /developer contact/);
    assert.doesNotMatch(html, /mailto:|undefined/);
  }
});

test("the home page links to both, and to the stores once they're set", () => {
  assert.match(homePage(), /href="\/privacy"/);
  assert.match(homePage(), /href="\/delete-account"/);
  assert.doesNotMatch(homePage(), /Google Play/);
  assert.match(homePage({ playStoreUrl: "https://play.example" }), /href="https:\/\/play\.example"/);
});
