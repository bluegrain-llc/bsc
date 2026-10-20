---
name: audit-ui-contracts
description: Audit this repository's linked UI contracts against implementation and tests, including omitted concepts, controls, transitions and integration boundaries that structural validation cannot discover.
---

Read `feature-specs/ui/README.md` and affected Behavior/Invariants, implementation
Entry Points and Test Places. Run `python3 scripts/check-feature-specs.py` read-only.
Use `--base SHA` impact reporting when a comparison point is supplied; examine
unmapped implementation changes rather than treating the mappings as exhaustive.

Trace the actual composables and service state machines in both directions:

- Inventory visible content/actions from implementation, including top bars,
  feedback/system dialogs, conditional controls, repeated widgets and empty/error
  states. Check that every modeled semantic entity has a glossary definition and
  linked instances; look for entities absent from the tables entirely.
- Compare containment/reading order and visibility/enabled conditions to layouts.
  Verify every flow action resolves to the current layout's actual control and
  action; inspect input edits, retries, cancellation, Back variants and callbacks.
- Follow initial and renewed bank challenges, local consent, reading/checkbox
  gates, delivery eligibility, autofill versus submission, preflight versus money
  authorization, logout/expiry, late responses and unknown-result reconciliation.
  Check all alternate entries and return contexts, not just the happy path.
- Verify boundaries against existing behavior specs: enrollment/setup and official
  recovery are not trusted login, demo cannot replace live responses, a receipt
  is not settlement, and reconciliation never resubmits the old transfer.
- Match claims to assertions in declared tests and identify missing evidence;
  declared targets and passing structural checks do not prove semantic coverage
  or owner-account bank compatibility.

Report concrete discrepancies with file/row and implementation/test evidence,
including omitted declarations and unlinked semantic mentions. For an authorized
maintenance task, correct contract defects and regenerate marked diagrams before
rerunning checks. For review-only requests, report findings without edits. Inspect
at least one layout and one flow in rendered Markdown when accepting a new pilot;
if rendering is unavailable, disclose that remaining verification rather than
claiming it occurred. No live bank or owner-device actions are part of this audit.
