# Classic native implementation

The native Android app implements the six approved page compositions, including the receipt and statement v2 document controls and the subsequently approved compact login alternative. Open [the comparison gallery](implementation/index.html) for actual production-composable captures beside the approved designs. Dark mode, a tablet and a 320 dp phone at 150% text have separate views.

Home now selects an eligible deposit account, shows its latest three actual transactions and routes account shortcuts consistently. Products, Services and More are working destinations. Navigation becomes a rail on tablets and hides during banking forms and receipts. Activity reads share a cancellation-aware account/currency cache with explicit retry, refresh and logout clearing.

Every receipt and statement uses the same icon-only **Share, Print, Download, Open** row, with localized accessible names and tooltips. Statements display and export the original bank PDF. Reviews keep explicit submission and authorization; receipt references do not imply final settlement. Account privacy, remembered access, biometrics, consent and uncertain outcomes retain their existing behavior.

Bundled Murecho and Noto Sans fonts work offline. Semantic light/dark colors, enlarged text, scrolling and 48 dp controls preserve native accessibility. Documentation and linked UI contracts describe the implemented behavior in all seven languages.

## Verification

The engineering APK passed resource compilation, 374 JVM tests and Android lint. Translation validation passed 1,108 entries across all seven languages. UI contract validation and generated diagrams passed. Python tooling passed 400 tests with Python 3.13. Impeccable Doctor reported zero findings after documentation synchronization.

Explicitly targeted, isolated API 35 emulator runs exercised Home/cache/navigation, account selection, transfer and service/card payment reviews, receipts, statements and all seven languages. The final affected regression suites passed 96 tests. Existing live-flow regression paths were also verified. API 26 document/Home/PDF checks passed, with legacy PDF cases correctly isolated in separate instrumentation processes.

The initial classic implementation received four material visual corrections, all scored resolved. The subsequently approved compact login passed a fresh independent full visual review after correcting the full-tablet capture. The disposition is **ship**, with no material fixes. This engineering review does not replace the signed release gates.

The 31 comparison captures come from the same production APK, with fictional transports and guest IPv4/IPv6 networking blocked before launch. Screenshot protection stays enabled; guarded in-process captures are confined to emulators. [Provenance](implementation/provenance.json) records APK/source/media hashes, geometry, language and theme. Origin metadata added to gallery copies leaves their pixel data unchanged.

The captured APK SHA-256 is `c6e2c56b4aef28b372234621548955c6488f80fe5b985795f21a858dd655635e`. Source identity describes the uncommitted working tree, with its complete main-source hash recorded in provenance.

These are unconfigured debug engineering fixtures. They are not distribution-signed candidate evidence. The owner has authorized PR, merge and release for 1.13.1 (53). These development captures do not establish signed-candidate acceptance or publication. Owner-device installation is outside this request.
