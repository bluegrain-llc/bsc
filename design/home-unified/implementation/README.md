# Native Unified Home captures

These PNGs are captures of production Compose components on the explicitly
selected API 35 emulator `emulator-5554`. Every account, balance, card, recipient
and transaction is fictional. They are separate from the approved browser study
in the parent directory. No owner device or live bank was used.

The light phone captures use 1080 × 2400 pixels at 420 dpi and normal text.
`BankHomeScreenTest` captures the collapsed Home, expanded account details,
account-only QR sheet and configured signed-out landing. The QR PNG is a capture
of the sheet content; the other PNGs capture the app content, excluding OS chrome.
The default Home shows all three recent rows. Expanded details and large-text
screens scroll naturally while retaining the navigation.

The native UI retains the existing forest header, balance card and typography.
Home owns deposit details, history, statements, number reveal/copy and QR entry.
The selector retains every bank product and actual card, including credit-only
catalogues. QR sharing has Share, Print, Download and Open in the shared order.
Scanning is inside Transfer or Add beneficiary and never submits a bank operation.

Verification uses fake transports and explicit emulator targets. The build, JVM
suite, seven-language translation checker, linked contract checker and Python
tooling suite pass. The linked Home layout and accounts flow were also inspected
as rendered Markdown. The final language/Home/login run passed all 47 tests. Across the focused regression runs, 164 distinct Android test methods passed, including card and statement access, QR documents, contextual scanning, expiry and unresolved-money handling. The JVM suite passed 374 tests; the Python 3.12 tooling suite passed 401 tests. Translation validation covers 1117 entries in all seven languages.


| Variant | Window | Text | Checks |
| --- | --- | --- | --- |
| Phone light | 1080 × 2400, 420 dpi | 100% | Home, expansion/QR return, one signed-out identity, catalogue/removal guards |
| [Phone dark](phone-dark/home.png) | 1080 × 2400, 420 dpi | 100% | Login landing, Home/receipt documents, expanded details/QR |
| [Narrow phone](phone-large-narrow/home.png) | 1080 × 2400, 540 dpi (320 dp wide) | 150% | Same three capture tests; recovery/security remain scrollable within the actual dialog window |
| [Tablet](tablet-light/home.png) | 1600 × 2560, 320 dpi (800 dp wide) | 100% | Same three capture tests; Home/Services/More use a rail |

All three capture tests passed in each additional variant. The emulator's
original density, size, text scale and light mode were restored after captures.
[Machine-readable verification](verification.json) records the reviewed debug APK
hash and check totals. These are development checks; no owner-device installation
or live-bank compatibility verification was performed.
