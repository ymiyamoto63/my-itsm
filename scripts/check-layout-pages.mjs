import { readFileSync } from "node:fs";
import { checkedPages, missingPages, missingPagesWithArguments, pagesWithArguments, routeSources, signedInPages } from "./layout-pages.mjs";

const sources = routeSources("frontend");
const spec = readFileSync("frontend/e2e/layout.spec.ts", "utf8");
const routes = signedInPages(sources);
const checked = checkedPages(spec);
const problems = [...missingPages(routes, checked), ...missingPagesWithArguments(pagesWithArguments(sources), spec)];
for (const problem of problems) console.error(problem);
process.exit(problems.length > 0 || routes.length === 0 || checked.length === 0 ? 1 : 0);
