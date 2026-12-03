import { globalIgnores } from 'eslint/config'
import { defineConfigWithVueTs, vueTsConfigs } from '@vue/eslint-config-typescript'
import pluginVue from 'eslint-plugin-vue'
import skipFormatting from '@vue/eslint-config-prettier/skip-formatting'

const staleQueryClient = {
  selector: "CallExpression[callee.property.name='clear'][callee.object.name=/[qQ]ueryClient$/]",
  message:
    'QueryClient.clear() detaches mounted useQuery observers, so they keep showing stale data such as the previous user. Use removeQueries or setQueryData instead.',
}

const requestKeyInPath = /\/[A-Z][A-Z0-9]*-[0-9]+\b/.source

export default defineConfigWithVueTs(
  {
    name: 'app/files-to-lint',
    files: ['**/*.{ts,mts,tsx,vue}'],
  },

  globalIgnores(['**/dist/**', '**/coverage/**']),

  pluginVue.configs['flat/recommended'],
  vueTsConfigs.strictTypeChecked,
  vueTsConfigs.stylisticTypeChecked,

  {
    name: 'app/rules',
    rules: {
      eqeqeq: ['error', 'always'],
      'no-restricted-syntax': ['error', staleQueryClient],
      'no-console': ['error', { allow: ['warn', 'error'] }],
      '@typescript-eslint/consistent-type-imports': 'error',
      '@typescript-eslint/switch-exhaustiveness-check': 'error',
      'vue/block-lang': ['error', { script: { lang: 'ts' } }],
      'vue/no-multiple-template-root': 'error',
      'vue/component-api-style': ['error', ['script-setup']],
      'vue/define-macros-order': 'error',
      'vue/no-unused-refs': 'error',
      'vue/no-useless-v-bind': 'error',
      'vue/prefer-true-attribute-shorthand': 'error',
    },
  },

  {
    name: 'app/xss-rules',
    files: ['src/**/*.{ts,vue}'],
    ignores: ['src/**/__tests__/**'],
    rules: {
      'vue/no-v-html': 'error',
      'vue/no-v-text-v-html-on-component': 'error',
      'no-eval': 'error',
      'no-new-func': 'error',
      'no-script-url': 'error',
      'no-restricted-properties': [
        'error',
        ...[
          { property: 'innerHTML' },
          { property: 'outerHTML' },
          { property: 'insertAdjacentHTML' },
          { property: 'srcdoc' },
          { object: 'document', property: 'write' },
          { object: 'document', property: 'writeln' },
        ].map((target) => ({
          ...target,
          message:
            'Writing HTML from strings lets text that people typed run as script. Render it with Vue templates, which escape it.',
        })),
      ],
    },
  },

  {
    name: 'app/tenant-relative-api',
    files: ['src/**/*.{ts,vue}'],
    ignores: ['src/**/__tests__/**'],
    rules: {
      'no-restricted-syntax': [
        'error',
        staleQueryClient,
        ...['Literal[value=/^\\/api\\//]', 'TemplateElement[value.raw=/^\\/api\\//]'].map(
          (selector) => ({
            selector,
            message:
              'An address that starts with /api/ reaches no tenant. Write api/... so that it starts at the tenant of the page (/t/<tenant>/).',
          }),
        ),
        {
          selector: 'MemberExpression[object.property.name="location"][property.name="origin"]',
          message:
            'The origin is outside the tenant of the page. Build the address with new URL(path, document.baseURI) so that it stays under /t/<tenant>/.',
        },
      ],
    },
  },

  {
    name: 'app/e2e-rules',
    files: ['e2e/**/*.ts'],
    rules: {
      'no-restricted-syntax': [
        'error',
        staleQueryClient,
        ...[
          `Literal[value=/${requestKeyInPath}/]`,
          `TemplateElement[value.raw=/${requestKeyInPath}/]`,
        ].map((selector) => ({
          selector,
          message:
            'A fixed request key such as IT-1 exists only after other tests ran, and not on a fresh database. Create the request in the test and use its key.',
        })),
        {
          selector:
            "ExpressionStatement[expression.argument.callee.property.name='click'] + ExpressionStatement[expression.argument.callee.property.name='reload']",
          message:
            'Reloading right after a click can cut off the request the click sent. Wait for what the page shows once it is saved before reloading.',
        },
        {
          selector:
            "ExpressionStatement[expression.argument.callee.property.name='click'] + :matches(ExpressionStatement, VariableDeclaration) CallExpression[callee.object.name='page'][callee.property.name='url']",
          message:
            'The URL right after a click may still be the old page. Wait for what the new page shows before reading the URL.',
        },
        ...['goto', 'get', 'post', 'put', 'delete', 'fetch'].flatMap((method) =>
          ['arguments.0.value', 'arguments.0.quasis.0.value.raw'].map((address) => ({
            selector: `CallExpression[callee.property.name='${method}'][${address}=/^\\//]`,
            message:
              'An address that starts with / leaves the tenant of the test (/t/<tenant>/). Write it without the leading slash.',
          })),
        ),
        {
          selector:
            "CallExpression[callee.property.name='getByRole'][arguments.0.value='button']:has(Property[key.name='name'][value.value='ログアウト'])",
          message:
            'Sign-out sits in the user menu, not on a button of its own. Call signOut(page) from ./fixtures.',
        },
      ],
    },
  },

  skipFormatting,
)
