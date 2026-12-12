# Vendored skills

| Skill | Source |
| --- | --- |
| grill-with-docs | mattpocock/skills `skills/engineering/grill-with-docs` |
| grilling | mattpocock/skills `skills/productivity/grilling` (called by grill-with-docs) |
| domain-modeling | mattpocock/skills `skills/engineering/domain-modeling` (called by grill-with-docs) |

Copied from https://github.com/mattpocock/skills at commit `bbadaa631c37af594e5a05c9cefacd9956136b18`.
This project does not keep ADRs, so the ADR parts of domain-modeling and grill-with-docs were removed.
License: MIT (see `LICENSE-mattpocock-skills`).

Besides these three mattpocock skills and pstack, the skills are this project's own `phase-review`, `full-audit`, `db-review`, `verify-approval` (formal check of approvals, from `/pstack:create-formal-verification-skill`) and `verify-itsm` (drives the running app, from `/pstack:create-verification-skill`; evidence goes to the ignored `.verify-evidence/`).

`.claude/rules/pstack-models.md` sets pstack's model per role (written by `/pstack:setup-pstack`).

pstack is not vendored. It is installed as a plugin from the `cursor-plugins`
marketplace (https://github.com/cursor/plugins), configured in `.claude/settings.json`.
