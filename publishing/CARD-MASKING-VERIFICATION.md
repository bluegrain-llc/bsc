# Card masking: 1.12.1 (28)

The complete card number is never rendered in visible or accessibility text,
even after opening details or copying. PAN-shaped bank identifiers are masked too.
The user can still explicitly copy the exact bank-supplied value to the sensitive
clipboard; neither suffixes nor product numbers reconstruct a PAN.

- Debug/demo/live JVM suites: 281 tests each, no failures or errors.
- Debug/demo/live builds and lint passed; Play APK/AAB, release lint and release
  manifest/asset/native alignment checks passed.
- Signed demo/live variant isolation, ZIP alignment and retained signer passed.
- Four targeted Android cases passed together: main card-service/copy flow,
  app-switch privacy, numeric PAN-as-identifier and seven-language normal/150%
  text-size screenshots (56 screens). The assertions reject full PAN text before
  opening details, after opening and after copying, while checking exact copies.
- The card script was revised before retaking native fictional footage. The
  approved card scene passed and the card chapter and overview were regenerated.
  Sampled exported frames show masked numbers, including during clipboard use.
- Translation checker: 1,046 entries and seven-language context parity passed.
- Feature-spec references passed, including the new masking regression.

Local evidence: `/tmp/bsc-card-mask-build.log`,
`/tmp/bsc-card-mask-distribution.log`, `/tmp/bsc-card-mask-play.log`,
`/tmp/bsc-card-mask-jvm.log`, `/tmp/bsc-card-mask-android.log`,
`/extra/dkropachev/bsc-card-mask-raw` and the retained screenshot/video review.

All bank transports and identities in these tests and recordings are fictional.
Bank authorization, current live compatibility and owner-account/device SMS
validation remain unresolved. No Play submission is included.
