# Preliminary emulator findings

These come from the first-five snapshot before all five review cycles. Final checkout must be rebuilt from final reviewed sources and every scene rerun.

## Verification combined challenge
`preliminary-rehearsals/verification-01/instrumentation.txt`: semantic `AnnotatedString` equality fails despite identical displayed masked characters. Compare `config[SemanticsProperties.EditableText].text` to masked string to ignore formatting annotations, while retain strict actual fake-bank challenge answer assertions. Current scene has expected password masks, code autofills, and no premature submission; failure arises in test comparison after callback. Parent to fix after chapter owner completes its five cycles.

Preliminary first-use 1/2/3, login 1/2, verification 2 pass. Actual full-speed recording and visual validation remain.

A disposable-snapshot-only fix replaced masked AnnotatedString equality with plain `.text` equality, preserving strict masked strings and exact challenge payload assertions. Rebuilt instrumentation APK successfully; verification-01 rehearsal now PASS. No production app change. Apply this proven fixture correction to owned source after its fifth review cycle finishes, then rerun final source.

Applied the proven masked-text assertion correction to source only after verification/review-5/result.json confirmed successful final independent cycle. Exact bank payload and no-premature-submit assertions remain. Final source compilation/rehearsal still required after all chapters merge.

Second preliminary snapshot: first-use/login/verification/accounts/history/statements, all 12 rehearsals PASS with the source assertion correction included. Snapshot app and instrumentation APK builds PASS, including compile of current transfer/payment/token helpers. Subsequent advanced rehearsals are in preliminary-rehearsals3.log. This remains preliminary because other chapters have not finished their five review cycles.

Advanced snapshot transfers 01/02/03 fail after actual SMS autofill because the fixture asserts visible plaintext 042719 in a password-masked node. The correct visual assertion is six mask characters via EditableText.text; retain existing exact submitted bank-code and single-send replay assertions. Failure occurs before showcaseAfterSms records callback, so validator correctly rejects incomplete scenes. Source chapter is still under its five owner review cycles; parent will prove fix in snapshot and apply once owner finishes.

Advanced snapshot: token 01/02/03 and transfer recipient-search 04 PASS. Payment 01/02 fail only on incorrect expected outstanding marker after a definite bank challenge. Current service clears that first request marker on definite challenge; awaiting explicit Verify is enforced by one submission and unchanged challenge. Correct assertion to assertFalse before Verify; retain final two submissions/exact replay and cleared marker assertions. Proof in disposable snapshot follows.

Snapshot-only corrected transfer masking and payment marker assertions compile and pass all six transfer/payment rehearsals. Combined with prior snapshots, all 21 scenes across nine revised chapters have passed preliminary rehearsal. Apply proven source corrections to transfers/payments after their owner five-cycle sequences finish; final reviewed-source rehearsal and recording still required.

Paced token activation pilot PASS in129.113s, 34 screenshots, but image inspection found black secure dialog pixels. Production LiveBankScreen has separate SecureOn policies for token and credential dialogs; MainActivity flag transform alone is insufficient. Shared preparer now changes both exact policies to SecureOff only in disposable generated source; two regression tests prove source stays secure and unknown new secure surfaces fail before copying. Production app unchanged. Rebuild/visual retest follows; prior pilot is not acceptable video evidence.

Paced token pilot with capture-only SecureOff policies PASS in129.31s. Inspected settled contract/end-consent, pending proof, Activated and account frames: visible native UI, no generated code. Some initial window-transition screenshots are blended before settled frame; shared screenshot helper now synchronizes through global Espresso/Instrumentation idle (never re-fetches a destroyed clicked node). It compiles; another paced check is running.

Payment reviewer5 completed with exit0. Applied proven definite-challenge marker assertion correction to SOURCE after all5cycles; one submission before Verify and exact two-step challenge replay/result assertions remain. Final source build/rehearsal required.

Transfer reviewer5 completed with exit0. Applied proven masked-character assertion correction to SOURCE after all5cycles; actual OTP callback, no premature second request, exact challenge replay and receipt checks remain unchanged. Final source build/rehearsal required.

Paced token pilot with global idle synchronization PASS in128.725s; inspected first contract hold screenshot006 and it is fully drawn without blended underlying account UI. The capture-only protected-dialog and screenshot-settling fixes now have compiled/runtime/visual evidence. All final recorded scenes still require their own visual inspection.

Remaining four-chapter preliminary rehearsal: beneficiaries01/03, cards01, QR01/02/03 and settings01/02/03 all PASS. Beneficiaries02 has same known fixture error as transfers: expecting plaintext in masked OTP field. Its five owner reviews are already complete. Replaced source/snapshot visual assertion with six mask characters while retaining exact deleted-recipient and posted-challenge assertions. Fresh rehearsal follows.

Final reviewed-source rehearsal passed30/31, with Settings02 exposing asynchronous Accessibility Back acceptance before the accounts destination. Earlier preliminary run passed by timing. Source fixture back(destinationTag) now performs exactly one accepted Back and explicitly waits for its expected destination before assertions; no retry/double Back, production behavior or scenario change. Final QA fixture regenerated from corrected source; full final-pair rehearsals will rerun.

Final APK-pair rehearsals: all31 scenes PASS on emulator-5580; fresh emulator-5582 Settings02 and native QR print-preview checks PASS. Both final recording groups started only after validating identical storyboard/app/test APK hashes against every rehearsal.

## Final recording and artifact follow-through

All 31 selected native recordings passed capture validation and actual raw-MP4
visual acceptance. Rejected infrastructure attempts remain excluded. RAW-001
(other-bank consent viewport) was corrected by moving the existing native scroll
before the ten-second reading pause; all 151 decoded consent/Send frames across
that pause are stable and fully readable. An unaligned source recorded during
emulator memory pressure was also retaken. Host-rendering recovery preserved the
application, package, signing identity and fictional-data boundary.

All recordings use the exact same application APK. Thirty use the original
instrumentation APK; one framed retake uses a separate, retained test APK/source
inventory. Schema2 evidence binds both exact builds without relabeling hashes.
Immutable raw source:
sha256:61ec818824dbead33c93fab0356f04407797acdcba579bee1f4b590a4b6caa45.

Fourteen edited masters and 98 narrated language variants are installed, with
matching captions/transcripts and reviewed poster frames. Every mandatory speech
cue fits its recorded state in all seven languages; bounded anticipation occurs
only while the actual tap/typing control is visibly ready. Source inputs retain
their actual timestamps. Final website unit/static checks pass; browser playback
verification is recorded separately when its current run completes.

Final local Chromium verification passed21language/viewport combinations and98localized audio/video/caption players. Website77tests and full static media/provenance/codec/caption/file-budget checks pass; actual deployment109.7MiB. Final overview94.067s, all14masters/98localized variants and14reviewed previews are present. Distributed APK/download/install identity records remain exact original bytes; no publicpush/publish or owner-device update occurred.
