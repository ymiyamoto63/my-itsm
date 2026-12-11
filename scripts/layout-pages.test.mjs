import assert from "node:assert/strict";
import { test } from "node:test";
import { readdirSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { checkedPages, missingPages, missingPagesWithArguments, pagesWithArguments, routeSources, signedInPages } from "./layout-pages.mjs";

test("lists the signed-in pages that open without a required parameter", () => {
  assert.deepEqual(
    signedInPages([
      `[
  { path: '/login', name: 'sign-in', component: SignInPage, meta: { public: true } },
  { path: '/', name: 'home', component: PortalHomePage },
  { path: '/requests/:requestKey', name: 'request', component: RequestPage },
  {
    path: '/work-report/:itServiceKey?',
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

test("reads the routes of every feature in the frontend", () => {
  const frontend = fileURLToPath(new URL("../frontend", import.meta.url));
  const featureRoutes = readdirSync(`${frontend}/src/features`, { recursive: true }).filter((file) =>
    file.endsWith("routes.ts"),
  );
  assert.ok(featureRoutes.length > 0);
  assert.equal(routeSources(frontend).length, featureRoutes.length + 1);
});

test("finds a page with arguments that the layout checks do not open", () => {
  const sources = [
    "{ path: '/assets/:assetId', component: A },\n{ path: '/queue/:requestKey', component: B },\n{ path: '/x/:id', meta: { public: true } }",
  ];
  assert.deepEqual(pagesWithArguments(sources), ["/assets/:assetId", "/queue/:requestKey"]);
  assert.deepEqual(missingPagesWithArguments(["/assets/:assetId", "/queue/:requestKey"], "const pages = found.map((each) => `/queue/${each.key}`)"), [
    "/assets/:assetId takes arguments, but frontend/e2e/layout.spec.ts opens no page like it: add one to pagesWithArguments so that the layout checks open it",
  ]);
});
