import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";

export function devDataFiles(directory) {
  return readdirSync(directory)
    .filter((name) => /^R__.*\.sql$/.test(name))
    .map((name) => ({
      name,
      sql: readFileSync(join(directory, name), "utf8"),
    }));
}

function description(name) {
  return name
    .replace(/^R__/, "")
    .replace(/\.sql$/, "")
    .replaceAll("_", " ");
}

function tables(sql, pattern) {
  return new Set(
    [...sql.matchAll(pattern)].map((match) => match[1].toLowerCase()),
  );
}

function tenantOf(sql) {
  return /set_config\('app\.tenant_id',\s*'([^']*)'/.exec(sql)?.[1] ?? null;
}

export function orderProblems(files) {
  const ordered = [...files].sort((a, b) =>
    description(a.name) < description(b.name)
      ? -1
      : description(a.name) > description(b.name)
        ? 1
        : 0,
  );
  const filled = ordered.map((file) => ({
    name: file.name,
    tenant: tenantOf(file.sql),
    inserts: tables(file.sql, /\bINSERT\s+INTO\s+(\w+)/gi),
    reads: tables(file.sql, /\b(?:FROM|JOIN|UPDATE)\s+(\w+)/gi),
  }));
  const problems = [];
  filled.forEach((file, position) => {
    for (const table of file.reads) {
      for (const later of filled.slice(position + 1)) {
        if (later.tenant === file.tenant && later.inserts.has(table)) {
          problems.push(
            `${file.name} uses ${table}, which ${later.name} fills only afterwards: rename ${file.name} so that it runs after ${later.name}`,
          );
        }
      }
    }
  });
  return problems;
}
