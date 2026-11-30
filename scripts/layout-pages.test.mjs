import assert from "node:assert/strict";
import { test } from "node:test";
import { checkedPages, missingPages, signedInPages } from "./layout-pages.mjs";

test("lists the signed-in pages that open without a required parameter", () => {
  assert.deepEqual(
    signedInPages([
      `[
  { path: '/login', name: 'sign-in', component: SignInPage, meta: { public: true } },
  { path: '/', name: 'home', component: PortalHomePage },
  { path: '/requests/:requestKey', name: 'request', component: RequestPage },
  {
    path: '/work-report/:projectKey?',
    name: 'work-report',
  },
]`,
    ]),
    ["/", "/work-report"],
  );
});

test("finds a page that the layout checks do not open", () => {
  const checked = checkedPages("const pages = [\n  '/',\n  '/queue',\n]\n");
  assert.deepEqual(checked, ["/", "/queue"]);
  assert.deepEqual(missingPages(["/", "/queue", "/admin/announcements"], checked), [
    "/admin/announcements is not in the pages of frontend/e2e/layout.spec.ts: add it so that the layout checks open it",
  ]);
});
