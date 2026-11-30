import { devDataFiles, orderProblems } from "./dev-data-order.mjs";

const files = devDataFiles("backend/src/main/resources/db/dev");
const problems = orderProblems(files);
for (const problem of problems) console.error(problem);
process.exit(problems.length > 0 || files.length === 0 ? 1 : 0);
