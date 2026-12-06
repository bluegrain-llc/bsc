# Alternative login proposal

Requested after the approved native implementation: “can you propose another design for login page”.

This browser design study was approved with “yes, i love it more fix app create pr and merge it”. It proposes a compact horizontal bank identity on forest chrome and a rounded semantic white/light or dark sheet containing the existing manual login fields, remembered-access checkbox, primary action, recovery and expandable security details. Current native copy supplies the Spanish labels and disclosure. Existing saved-access/biometric flows are retained as implementation boundaries.

`screen.html` demonstrates composition and basic control affordances. Its sign-in, recovery and cancel actions display a simulation notice and never send credentials. `index.html` compares the proposal with the current Android capture and exposes dark and enlarged-text previews. This browser study is not an Android implementation or acceptance evidence. Its approved composition is now implemented natively; current app captures are linked from the page. The study itself did not change banking APIs, persistence or authentication.

Fonts are offline copies of the app's Murecho assets; the OFL license is in `fonts/`. The existing comparison screenshot retains its capture provenance under `../implementation/provenance.json`.
