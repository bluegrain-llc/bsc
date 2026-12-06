# Linked UI contracts pilot

The pilot models live login → unified Home with expandable account details → own-account transfer →
review with explicit Send → bank authorization → result. App consent, errors,
cancellation, session closure and money reconciliation are included. Enrollment,
required security setup, official recovery, native token enrollment, payments,
beneficiaries, cards, statements, QR, privacy/settings and demo behavior retain
explicit boundaries to existing behavior contracts. This is an engineering model
of the current native client, not a live-bank compatibility claim.

Maintain Markdown tables; commit their generated Mermaid sections alongside them.
Existing Behavior, Invariants, Entry Points and Test Places remain authoritative.
A flow's first state is its conventional entry; a link to a particular state is
an explicit alternate entry (for example a contract or unknown result).
Rows with the same trigger represent conditional bank/local outcomes; the Outcome
cell states the guard. A transition describes the completed interaction; bank
requests can show the feedback host while pending. Event rows describe alternate
responses, expiry or platform callbacks rather than additional owner actions.

## Layers and references

```mermaid
flowchart TD
    Flows["User flow specs"] --> Layouts["Semantic layouts"]
    Flows --> Glossary["Glossary"]
    Layouts --> Glossary
```

- [Glossary](glossary.md): `ID | Name | Category | Definition`. Categories are
  `concept`, `page`, `widget`, `action`, `event`, `state`. Stable lowercase kebab
  IDs use an explicit anchor in the ID cell: `<a id="c-account"></a>c-account`.
  Definitions can link only to other glossary terms. Names supply diagram labels.
- [Layouts](layouts.md): each `## layout-id` has exactly one maintained table:
  `Element | Parent | Concept | Widget | Actions | Content | Visible in`.
  Element IDs use the same anchor convention and identify instances; parents are
  raw IDs in the same layout, `—` only for its one root. The root references a
  glossary page. Table order supplies reading order, including children. Concept
  references use `concept`/`page`; Widget uses `widget`; Actions use `action`, or
  `—` for passive elements. Content links its semantic concepts and describes
  values and conditions without copying translated strings. Visible in is
  `always` or glossary `state` references (any matching state makes it eligible).
  Instance conditions can further constrain visibility, enabled state or content.
  Two pickers share a widget definition and keep separate element IDs. Layouts
  contain no navigation, flow links or links to other layouts.
- User Flows: optional `## User Flows` immediately after Behavior in an indexed
  feature. Each `### flow-id` has exactly two maintained tables:
  `State | Meaning | Layout` and `From | Trigger | Element | Outcome | To`.
  State IDs use explicit anchors. Meaning references glossary states. Layout is
  one link to a layout heading. A boundary instead has `—` and one link in Meaning
  to the existing behavior spec's `#behavior`. From is a raw state ID in this flow.
  Trigger references glossary `action`/`event`; an action requires a single linked
  element in the current state's layout declaring that action. Events use `—`.
  Outcome references glossary semantics and describes guards/consequences. To is
  one link to a declared state or flow, including another feature. Reenter the same
  flow through an explicit state ID. A state name in
  another flow must be linked explicitly; prose alone is not a destination.

Use linked glossary references for semantic mentions in new tables and definitions;
ordinary explanatory connective prose needs no separate term. A concept omitted
entirely cannot be found by structural checking: audit call sites and rendered
screens as well. Labels on maintained links aid reading; glossary Names, rather
than those labels, determine generated node/edge names. IDs are unique within a
document; element IDs are also unique across layouts. Never reuse an existing ID
for a different meaning. Boundary rows do not assert coverage of the other journey.

## Generate and verify

From the repository root:

```sh
python3 scripts/check-feature-specs.py --write-diagrams
python3 scripts/check-feature-specs.py --base HEAD --report artifacts/ci/specs.json
python3 -m unittest discover -s scripts/tests
```

Validation is read-only by default. Every layout/flow section needs exactly one
adjacent block, initially empty:

```html
<!-- ui-diagram:section-id:start -->
<!-- ui-diagram:section-id:end -->
```

`--write-diagrams` replaces only those blocks, after references/structure validate.
It never rewrites maintained tables. The generated subset is `flowchart TD`, quoted
rectangular nodes and directed edges with optional quoted labels; special label
characters use Mermaid numeric entities. Layout edges mean containment, not
navigation. Flow edges mean declared transitions. An adjacent generated table
links every node to maintained rows and glossary definitions; it works without
Mermaid rendering. No network renderer or JavaScript dependency is needed in CI.

`--base SHA` is advisory: diff against that commit, including staged/unstaged and
untracked implementation files. Use current and base Entry Points and Test Places
mappings, including both sides of renames. Unmapped files are reported explicitly;
the report does not require an arbitrary documentation edit for every code change.
It does not infer ownership from imports or prove tests ran. `--report PATH` retains
JSON errors, declared test mappings, pilot/unmigrated counts and optional impact.
CI archives this report even when validation fails. Four modeled features are
partial pilot coverage; eight unmigrated features are listed separately, never as
an inferred coverage percentage.

## Maintenance and audit

Use the repository-local [maintain skill](../../.agents/skills/maintain-ui-contracts/SKILL.md)
when relevant implementation or contracts change and the
[audit skill](../../.agents/skills/audit-ui-contracts/SKILL.md) when reviewing their
agreement. Audit the declared graph and look for concepts and controls missing
from declarations entirely. Validate with synthetic banking data only. Existing
behavior test mappings, rather than the diagrams, identify the applicable Android
or JVM verification. Documentation/tooling-only changes need Python checks, not
owner-device updates or bank requests.
