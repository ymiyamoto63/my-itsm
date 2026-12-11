import { existsSync, readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";

export function routeSources(frontend) {
  const features = join(frontend, "src/features");
  return [
    join(frontend, "src/app/router.ts"),
    ...readdirSync(features)
      .flatMap((group) => readdirSync(join(features, group)).map((feature) => join(features, group, feature, "routes.ts")))
      .filter((file) => existsSync(file)),
  ].map((file) => readFileSync(file, "utf8"));
}

export function signedInPages(sources) {
  return sources.flatMap((source) =>
    source
      .split(/(?=\bpath:\s*')/)
      .slice(1)
      .filter((route) => !/public:\s*true/.test(route))
      .map((route) => /^path:\s*'([^']*)'/.exec(route)[1])
      .map((path) => path.replace(/\/:\w+\?/g, "") || "/")
      .filter((path) => !path.includes(":")),
  );
}

export function checkedPages(spec) {
  const list = /const pages = \[([^\]]*)\]/.exec(spec);
  return list === null ? [] : [...list[1].matchAll(/'([^']*)'/g)].map((match) => match[1]);
}

export function missingPages(routes, checked) {
  return routes
    .filter((path) => !checked.includes(path))
    .map(
      (path) =>
        `${path} is not in the pages of frontend/e2e/layout.spec.ts: add it so that the layout checks open it`,
    );
}

export function pagesWithArguments(sources) {
  return sources.flatMap((source) =>
    source
      .split(/(?=\bpath:\s*')/)
      .slice(1)
      .filter((route) => !/public:\s*true/.test(route))
      .map((route) => /^path:\s*'([^']*)'/.exec(route)[1])
      .map((path) => path.replace(/\/:\w+\?/g, ""))
      .filter((path) => path.includes(":")),
  );
}

export function missingPagesWithArguments(routes, spec) {
  const opened = [...spec.matchAll(/['`](\/[^'`\s]*)['`]/g)].map((match) => match[1]);
  return routes
    .filter((route) => {
      const pattern = new RegExp(`^${route.replace(/:\w+/g, "(?:\\$\\{[^}]+\\}|[^/]+)")}$`);
      return !opened.some((path) => pattern.test(path));
    })
    .map(
      (route) =>
        `${route} takes arguments, but frontend/e2e/layout.spec.ts opens no page like it: add one to pagesWithArguments so that the layout checks open it`,
    );
}
