# Transfers — independent review and fix, cycle 2 of 5

Result: **1 verified finding fixed**. Four scenarios, their order, beat IDs, titles and method bindings remain stable. No production, translation, shared capture or website files changed.

## Inspected evidence

- Repository `AGENTS.md`; `README.md` current scope, website ownership and integration boundaries; `feature-specs/README.md`; `feature-specs/ui/README.md`; `.agents/skills/audit-ui-contracts/SKILL.md`.
- Current owned `chapters/transfers.json`, complete `scripts/capture/video-scripts.json`, and `scripts/capture/ShowcaseTransfersChapterTest.kt`; wrapper timing, SMS provenance and lifecycle in `ShowcasePacing.kt` and `ShowcaseScript.kt`.
- Transfer and authorization Behavior/Invariants, implementation entry points and mapped tests in `feature-specs/transfers-and-payments.md` and `feature-specs/bank-authorization.md`. Compared the transfer/review/operation-challenge layouts and own-transfer-review/authorize-submit transitions against actual composables.
- Production `LiveTransferScreen.kt`, `AccountPicker.kt`, `BankingApp.kt` (`Page`), `Components.kt` (`DetailLine`), `AutomaticBankCode.kt`, `BankSmsCodeReader.kt`, `network/LivePayments.kt`, and decimal rendering in `i18n/UiText.kt`. Read current Spanish assertion text at its resource definitions; no copy changes made.
- Mapped instrumentation assertions in `AutomaticOperationCodeTest.moneyFlow` / `transferRetainsExplicitReviewThenFillsSmsAndWaitsForVerify`, `AccountSourceScreenTest.toolbarAndAndroidBackRestoreDraftAndEditsRequestNewQuoteWithoutSending`, and `LiveScreenTest.beneficiaryPreloadWaitsOnlyWhenPickerOpensAndSearchSelectsExactRecipient`; fixed-locale fixture in `SpanishTestTheme.kt`.

## Finding and fix

**T2-01 — Off-screen transfer controls use an ambiguous swipe host.**

Before this review, `ShowcaseTransfersChapterTest.reveal` selected `compose.onNode(hasScrollAction())`. Production `Page` is vertically scrollable (`BankingApp.kt:177`), while the transfer form also contains the horizontally scrollable category-chip row (`LiveTransferScreen.kt:449`). Both expose scrolling semantics. Whenever `reveal` needs an actual form swipe, such as to reach Continue below the amount/help content, the supposedly singular matcher can match both and fail before reaching review. This is a concrete source-level selector defect; no emulator failure is claimed.

Fixed `ShowcaseTransfersChapterTest.kt:177`: retain the scroll-action requirement and additionally require `SemanticsProperties.VerticalScrollAxisRange`. The helper now targets the vertical page rather than the category row. Real `showcaseSwipe` pacing and event logging remain in place. Added the cycle-2 evidence note to the owned JSON fragment.

## Scene agreement

| Beat | Exact capture test | Review result |
| --- | --- | --- |
| `transfers-01` | `ShowcaseTransfersChapterTest#ownAccountsSms` | Fixed payer, unified own-account destination, quote/costs, single explicit Send, empty/filled Android OTP field, explicit Verify and fictional bank receipt agree with current UI. Uses the corrected swipe helper. |
| `transfers-02` | `ShowcaseTransfersChapterTest#sameBankSms` | Same sequence with the exact distinct saved Santa Cruz recipient and same-bank transaction type. Uses the corrected swipe helper. |
| `transfers-03` | `ShowcaseTransfersChapterTest#otherBankSms` | Other-bank quote requires the offered ACH selection before Send; supplied policy and selected network are asserted. Uses the corrected swipe helper. |
| `transfers-04` | `ShowcaseTransfersChapterTest#searchExactRecipientWithoutSubmitting` | General source picker remains unselected, accent-insensitive multi-term search selects María Ficticia, and no quote/delivery/write occurs. Uses the corrected swipe helper when the destination needs scrolling. |

The existing three transfer tests preserve the reviewed transaction/payee across challenge replay, assert zero writes before Send and no answer during autofill, check replacement delivery ID and opaque challenge metadata, and check persisted duplicate protection at each money request. Fixtures fail unexpected routes and supply only fictional customer/account/receipt data through the production fake-client transport. Login occurs before content installation. No separate obsolete confirmation dialog, visible generated token, manual SMS typing, fabricated native consent dialog or settlement claim was introduced.

## Verification and limits

- `python3 scripts/check-feature-specs.py` passed: 12 features, no structural/reference failures, 0 explicit declared coverage gaps. This validates declarations, not execution or semantic completeness by itself.
- A read-only Python check parsed the owned JSON, checked required chapter fields and four stable ordered beat IDs, resolved all four scene methods to concrete `@Test fun` declarations, checked Boolean autofill flags, and confirmed the vertical-scroll matcher replaced the ambiguous selector. Passed.
- Installed executable observed at `/home/dmitry.kropachev/.local/bin/codex`, reporting `codex-cli 0.163.0`; no alternative agent CLI was invoked.
- No Gradle, compilation, emulator, device, APK installation, bank calls, commits or pushes performed. Static review cannot establish actual screenshot framing, clipped-text behavior, native-speed duration below approximately 175 seconds, or runtime success. Parent must compile and rehearse all four exact methods, then inspect the 8-second review/result holds, 10-second money-consequence hold and 5.5-second filled-SMS hold in footage. No rendered Markdown/Android visual inspection was performed in this review.

## Shared requests

No additional shared-code fix requested. Parent must merge the owned fragment into the shared manifest and regenerate the shared scenario documentation as already assigned; the current shared manifest still intentionally references the older transfer scene classes pending that merge. Parent owns lifecycle preparation, compilation, rehearsal, recording and website captions/media.
