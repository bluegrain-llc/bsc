---
name: maintain-ui-contracts
description: Maintain this repository's linked UI glossary, semantic layouts and user flows when changing modeled banking UI behavior or contracts. Keep unmigrated journeys as explicit boundaries.
---

Read `feature-specs/ui/README.md`, affected feature Behavior/Invariants and their
Entry Points/Test Places before editing. Inspect current implementation and tests,
including any workspace changes. Existing behavior contracts remain authoritative;
resolve differences from evidence instead of changing the app to fit a diagram.

Update glossary definitions first, semantic layouts next, then User Flows. Reuse
stable widget/action/concept definitions across element instances. Link semantic
mentions, specify visible/enabled conditions, preserve bank/user text, distinguish
preflight from submission and keep consent, cancellation, expiry and uncertain
outcomes explicit. Keep layouts free of navigation and flow dependencies. Link
unmodeled journeys to existing `#behavior` boundaries without claiming coverage.

Run `python3 scripts/check-feature-specs.py --write-diagrams`, inspect the table and
diagram diff, then run the checker read-only and the Python tooling suite. For
implementation changes, use the affected spec's existing test mappings and build
instructions; UI copy also follows `TRANSLATIONS.md`. An optional `--base SHA`
impact report locates declared owners; unmapped changes do not automatically
require a spec edit. Use the audit skill to verify semantic agreement before
calling the pilot complete. Do not modify owner-device state or contact the bank
as part of contract maintenance.
