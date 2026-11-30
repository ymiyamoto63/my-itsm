import { readFileSync } from "node:fs";
import { checkedPages, missingPages, routeSources, signedInPages } from "./layout-pages.mjs";

const routes = signedInPages(routeSources("frontend"));
const checked = checkedPages(readFileSync("frontend/e2e/layout.spec.ts", "utf8"));
const problems = missingPages(routes, checked);
for (const problem of problems) console.error(problem);
process.exit(problems.length > 0 || routes.length === 0 || checked.length === 0 ? 1 : 0);
