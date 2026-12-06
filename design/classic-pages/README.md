# Classic page designs

This is the classic page design set following the request: “let's start over, do classic design, including per UI pages.” The owner approved it with: “i love this design fix issues that impecable found”.

Open [the design gallery](index.html) to compare all six approved pages, or [the working Android captures](implementation/index.html) to compare implementation with the designs. [Implementation notes](IMPLEMENTATION.md) record scope and verification. Select any image to inspect its full-resolution file.

| Page | Full-size design |
| --- | --- |
| Login | [Approved compact login](login-alternative/) · [original design](01-login.png) |
| Home | [02-home.png](02-home.png) |
| Payment review | [03-payment-review.png](03-payment-review.png) |
| Transfer review | [04-transfer-review.png](04-transfer-review.png) |
| Receipt | [05-receipt-v2.png](05-receipt-v2.png) |
| Statements | [06-statements-v2.png](06-statements-v2.png) |

The [original classic concept](reference/classic.png) supplies the forest, white and mint palette, rounded humanist lettering, grouped information and primary-action placement. The bank-building identity is retained. The six screens are unobstructed portrait designs, approximately 390:844 in proportion; exact pixel dimensions and hashes are recorded in [prompts.json](prompts.json).

These are approved raster mockups generated with the built-in image generation tool. All credentials, names, accounts, amounts, transaction records and statement contents are fictional. They are design material, not captures of a working app. Buttons and document controls shown inside the images are illustrative. The receipt describes a recorded movement without asserting final settlement. The statement preview is a fictional layout example; implementation must display the bank's original PDF.

## Approved implementation contract

Review the full set for composition, text size, density, identity and navigation. Payment and transfer screens show review before explicit confirmation. Home shows the four destinations and account shortcuts. Receipt and statement screens use one matching icon-only row: Share, Print, Download, Open. The [shared document-action contract](document-actions.md) defines consistent icons and accessible names for every document surface.

The owner requested this document-action revision after approving the six page compositions. The gallery shows the two revised v2 designs. The original approved receipt and statement images remain unchanged, with their provenance retained in the manifest's previous versions. This revision changes only the document-action area.

The six page compositions are approved. The concepts establish the six main pages from the reference; they do not yet specify every form, destination, biometric prompt, error, loading or accessibility state. Production implementation must preserve those existing behaviors, follow the device theme, support all seven languages and use semantic text and controls. The pictures must never become raster UI in the app.

The earlier implementation was checkpointed at `2252aae` on `redesign/showcase-correction`. The design reset lives on `design/classic-pages`, based on the earlier baseline. After approving the revised document controls, the owner requested native implementation with “perfect now implement it”. The native app now implements this set. Release work remains stopped; signing configuration, version reservations, owner devices and public downloads are unchanged.

Exact initial and correction prompts, input references, generated source paths and final hashes are retained in [prompts.json](prompts.json). Each final PNG also embeds its final prompt and has an adjacent JSON sidecar. Matching private review copies are under `.impeccable/mocks/classic-pages/`.

The owner subsequently approved the [compact login alternative](login-alternative/) with “yes, i love it more fix app create pr and merge it”, then requested release. It supersedes the original login composition, retaining the other five pages and existing banking behavior.
