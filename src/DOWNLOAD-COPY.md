# Download page content context

`download-copy.json` contains complete Spanish (authoritative meaning), English,
German, French, Russian, Ukrainian and Brazilian Portuguese catalogues. Its
`context` map supplies shared guidance, and adjacent `_fieldContext` comments
document every translated field, including each installation step title/body,
in all seven languages. The loader removes comment metadata before rendering;
the checker verifies its coverage, adjacency and agreement. Values are plain
text, have no arguments and are escaped by `scripts/build.py`. No bank-provided
text or personal data is translated or rewritten. These are website catalogues;
Android XML resources and their acceptance flow are unchanged.

| Keys | Rendering and meaning |
| --- | --- |
| `action` | Landing-page/header navigation to the sole signed Android release's download details. |
| `title`, `intro` | Download document title, metadata and opening copy. Identifies the project's signed Android release; no demo choice or installation tutorial. |
| `liveTitle`, `liveBody` | Independent, experimental real-banking app description; preserves lack of bank endorsement and unresolved compatibility/validation. |
| `detailsAction` | Landing-page link to download details and risks before the APK. |
| `whyTitle`, `whyBody` | Developer-attributed direct-distribution rationale, not a legal finding or bank approval. |
| `securityTitle`, `securityBody`, `verificationBody` | Project distribution-key signature, checksums, developer intent and security limitations. A signature/checksum does not certify safety. |
| `riskTitle`, `riskBody`, `liabilityBody` | Existing financial/data/access risks and qualified liability notice; preserves non-waivable rights. |
| `downloadTitle`, `downloadBody`, `downloadAction` | Sole live APK download after independence/privacy/risk disclosures. Voluntary choice, not bank approval or a rights waiver. |
| `checksumLabel` | Current signed APK filename and exact SHA-256 from `downloads.json`. |
| `backLabel` | Return to the matching-language tour; language navigation stays on the download route. |

The owner requested removal of the old demo download and Android third-party
installation tutorial. Those cards, steps, source-permission instructions,
illustrations and external installation-help links are no longer rendered.
Historical capture files retain their original provenance; the published APK and
its signing identity are unchanged. Future imports preserve the advertised
live-only edition set.

Primary sources checked on 2026-10-16:

- https://support.google.com/android/answer/9457058
- https://support.google.com/googleplay/answer/2812853

The store-publication explanation is the owner's supplied rationale, attributed
to the developer. No specific BSC clause or bank approval was independently
established. Security wording is an intent statement with explicit limits, not
an unsupported virus-free guarantee. No native-speaker or legal certification
is claimed.
