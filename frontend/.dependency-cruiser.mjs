export default {
  forbidden: [
    {
      name: 'no-circular',
      severity: 'error',
      comment: 'Circular imports make load order and refactoring fragile.',
      from: {},
      to: { circular: true },
    },
    {
      name: 'no-orphans',
      severity: 'error',
      comment: 'A module nothing imports is dead code. Delete it or import it.',
      from: {
        orphan: true,
        pathNot: ['\\.d\\.ts$', '(^|/)[^/]+\\.config\\.[cm]?[jt]s$', '__tests__/', '\\.spec\\.ts$'],
      },
      to: {},
    },
    {
      name: 'not-to-unresolvable',
      severity: 'error',
      from: {},
      to: { couldNotResolve: true },
    },
    {
      name: 'no-undeclared-dependency',
      severity: 'error',
      comment: 'Every npm package imported must be listed in package.json.',
      from: {},
      to: { dependencyTypes: ['npm-no-pkg', 'npm-unknown'] },
    },
    {
      name: 'no-dev-dependency-in-app-code',
      severity: 'error',
      comment: 'Code that ships to the browser may not import devDependencies.',
      from: { path: '^src/', pathNot: ['__tests__/', '\\.spec\\.ts$'] },
      to: { dependencyTypes: ['npm-dev'], dependencyTypesNot: ['type-only'] },
    },
    {
      name: 'no-test-code-in-app-code',
      severity: 'error',
      from: { path: '^src/', pathNot: ['__tests__/', '\\.spec\\.ts$'] },
      to: { path: ['__tests__/', '\\.spec\\.ts$'] },
    },
    {
      name: 'shared-imports-only-shared',
      severity: 'error',
      from: { path: '^src/shared/' },
      to: { path: '^src/(app|features)/' },
    },
    {
      name: 'features-do-not-import-app',
      severity: 'error',
      from: { path: '^src/features/' },
      to: { path: '^src/app/' },
    },
    {
      name: 'other-features-only-through-index',
      severity: 'error',
      comment: 'Import another feature only from its index.ts, the API it chooses to expose.',
      from: { path: '^src/features/([^/]+/[^/]+)/' },
      to: {
        path: '^src/features/',
        pathNot: ['^src/features/$1/', '^src/features/[^/]+/[^/]+/index\\.ts$'],
      },
    },
    {
      name: 'features-live-in-a-group',
      severity: 'error',
      comment: 'Place a feature in a group of related features: src/features/<group>/<feature>/.',
      from: { path: '^src/features/', pathNot: '^src/features/[^/]+/[^/]+/' },
      to: {},
    },
    {
      name: 'app-uses-features-through-index',
      severity: 'error',
      from: { path: '^src/app/' },
      to: { path: '^src/features/', pathNot: '^src/features/[^/]+/[^/]+/index\\.ts$' },
    },
  ],
  options: {
    doNotFollow: { path: 'node_modules' },
    tsPreCompilationDeps: true,
    tsConfig: { fileName: 'tsconfig.app.json' },
    enhancedResolveOptions: {
      exportsFields: ['exports'],
      conditionNames: ['import', 'require', 'node', 'default', 'types'],
      extensions: ['.ts', '.vue', '.js', '.mjs', '.json'],
    },
    reporterOptions: {
      text: { highlightFocused: true },
    },
  },
}
