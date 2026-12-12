# Vendored skills

| Skill | Source |
| --- | --- |
| grilling | mattpocock/skills `skills/productivity/grilling` |
| playwright-cli | `@playwright/cli` 0.1.26 (`npx playwright-cli install --skills`, Apache-2.0) |

Copied from https://github.com/mattpocock/skills at commit `bbadaa631c37af594e5a05c9cefacd9956136b18`.
License: MIT (see `LICENSE-mattpocock-skills`).

`playwright-cli` drives a browser from the shell for agents. The CLI is a devDependency of `frontend`: run it as `npx playwright-cli` (or `npm run playwright-cli --`) in `frontend/`. When `@playwright/cli` is upgraded, install the skill again.

Besides these vendored skills and pstack, the skills are this project's own `phase-review`, `full-audit`, `db-review`, `verify-approval` (formal check of approvals, from `/pstack:create-formal-verification-skill`) and `verify-itsm` (drives the running app, from `/pstack:create-verification-skill`; evidence goes to the ignored `.verify-evidence/`).

`.claude/rules/pstack-models.md` sets pstack's model per role (written by `/pstack:setup-pstack`).

pstack is not vendored. It is installed as a plugin from the `cursor-plugins`
marketplace (https://github.com/cursor/plugins), configured in `.claude/settings.json`.
