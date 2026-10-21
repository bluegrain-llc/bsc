# Feature Name

## Summary

Describe the user-visible purpose, live/demo scope and integration limits.

## Behavior

Describe entry/defaults, user actions, state transitions, bank-controlled choices,
success evidence, errors, cancellation and recovery. State what survives logout,
backgrounding and process death where relevant. Distinguish implementation
coverage from owner-account validation. Link related feature contracts.

Optional linked UI contracts go in a `User Flows` section immediately after
Behavior. Follow [the UI schema](ui/README.md); omit that section until modeled.

## Entry Points

Use local Markdown links to implementation files and supporting research.

## Subfeatures

### Subfeature Name

Describe its contract. Add Entry Points or Invariants if they clarify ownership.
Keep subfeatures in this document.

## Invariants

- State observable guarantees that must survive refactors, including consent,
  exact currencies, data retention and uncertain outcomes where applicable.

## Test Places

Copy every heading exactly from README. In an applicable place, list concrete
plain repository-relative `path/Test.kt:functionName[,functionName]` targets or
`missing`. Descriptions explain behavior without test file references. A place
that does not apply has Description and Status containing `Not covered` instead
of Test cases. Replace every placeholder before adding the spec to the index.

### domain-unit (exact money, local data and token algorithms)

#### Description

Describe the domain expectations or why this place does not apply.

#### Test cases

- Main domain behavior: missing

### bank-api (bank protocol and service state machines with fake transports)

#### Description

Describe request, response, challenge and uncertainty expectations or non-applicability.

#### Test cases

- Main bank contract: missing

### presentation-unit (locale, formatting and presentation helpers)

#### Description

Describe helper expectations or why this place does not apply.

#### Test cases

- Main presentation behavior: missing

### android-instrumentation (Compose flows and Android platform integration)

#### Description

Describe user actions, lifecycle/platform expectations and environment prerequisites.

#### Test cases

- Main user flow and cancellation: missing

## Test Generation Notes

Describe positive, rejection, edge, cancellation, process-restart and regression
cases. Use fictional data/fake banking transports and explicit emulator targets.
Do not prescribe automated owner-account validation or invent unsupported scope.
