import { globalIgnores } from 'eslint/config'
import { defineConfigWithVueTs, vueTsConfigs } from '@vue/eslint-config-typescript'
import pluginVue from 'eslint-plugin-vue'
import skipFormatting from '@vue/eslint-config-prettier/skip-formatting'
import vitest from '@vitest/eslint-plugin'
import playwright from 'eslint-plugin-playwright'
import vuejsAccessibility from 'eslint-plugin-vuejs-accessibility'

const staleQueryClient = {
  selector: "CallExpression[callee.property.name='clear'][callee.object.name=/[qQ]ueryClient$/]",
  message:
    'QueryClient.clear() detaches mounted useQuery observers, so they keep showing stale data such as the previous user. Use removeQueries or setQueryData instead.',
}

const browserDialogs = ['alert', 'confirm', 'prompt'].map((name) => ({
  name,
  message:
    "The browser's own dialogs look unlike the app and block the page. Ask with confirmAction from @/shared/ui/confirm and report with notify from @/shared/ui/toast.",
}))

const browserStorage = ['localStorage', 'sessionStorage'].map((name) => ({
  name,
  message:
    'What the browser keeps stays for the next person on a shared device. Keep settings with readStored and writeStored from @/shared/ui/stored, and text people type with useStoredDraft from @/shared/ui/stored-draft, which is cleared at sign-in and sign-out.',
}))

const requestKeyInPath = /\/[A-Z][A-Z0-9]*-[0-9]+\b/.source

export default defineConfigWithVueTs(
  {
    name: 'app/files-to-lint',
    files: ['**/*.{ts,mts,tsx,vue}'],
  },

  globalIgnores(['**/dist/**', '**/coverage/**']),

  pluginVue.configs['flat/recommended'],
  vuejsAccessibility.configs['flat/recommended'],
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
      'vuejs-accessibility/label-has-for': [
        'error',
        { required: { some: ['nesting', 'id'] }, allowChildren: true },
      ],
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
        ...['alert', 'confirm', 'prompt'].map((property) => ({
          object: 'window',
          property,
          message:
            "The browser's own dialogs look unlike the app and block the page. Ask with confirmAction from @/shared/ui/confirm and report with notify from @/shared/ui/toast.",
        })),
      ],
      'no-restricted-globals': ['error', ...browserDialogs, ...browserStorage],
    },
  },

  {
    name: 'app/storage-access',
    files: ['src/shared/ui/stored.ts', 'src/shared/ui/stored-draft.ts'],
    rules: {
      'no-restricted-globals': ['error', ...browserDialogs],
    },
  },

  {
    name: 'app/unit-test-rules',
    files: ['src/**/__tests__/**/*.ts'],
    plugins: { vitest },
    rules: {
      ...Object.fromEntries(
        Object.keys(vitest.configs.recommended.rules).map((rule) => [rule, 'error']),
      ),
      'vitest/expect-expect': ['error', { assertFunctionNames: ['expect', 'expectTypeOf'] }],
    },
  },

  {
    name: 'app/e2e-test-rules',
    files: ['e2e/**/*.ts'],
    plugins: { playwright },
    rules: {
      'playwright/expect-expect': 'error',
      'playwright/missing-playwright-await': 'error',
      'playwright/no-conditional-expect': 'error',
      'playwright/no-focused-test': 'error',
      'playwright/no-identical-title': 'error',
      'playwright/no-skipped-test': 'error',
      'playwright/no-standalone-expect': 'error',
      'playwright/no-unnecessary-assertions': 'error',
      'playwright/no-useless-not': 'error',
      'playwright/valid-expect': 'error',
      'playwright/valid-expect-in-promise': 'error',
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
        {
          selector:
            "CallExpression[callee.property.name='getByRole'][arguments.length=1][arguments.0.value='status']:not(FunctionDeclaration[id.name='statusMessage'] CallExpression)",
          message:
            'The loading skeleton is a status too, and it can show at the same moment as a message. Call statusMessage(scope) from ./fixtures.',
        },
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
