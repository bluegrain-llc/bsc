# Repository guidance

When the repository rule startup hook reports a refresh error, run
`$dk-repo-rules refresh` and read its index before changing code. If the refresh
still fails, read the repository guidance files directly and disclose that the
private index may be stale.

For UI copy, translations, text resources or changes to their usage, read and
follow [TRANSLATIONS.md](TRANSLATIONS.md). Review wording at its call sites,
maintain an adjacent context comment for every string/plural in all seven
languages, and run the translation checker and relevant Android checks.
Preserve bank/user text, formatting arguments, consent and operation-outcome
meaning. Use explicit emulator targets and fake banking data for UI tests.

See [README.md](README.md) for build instructions and integration boundaries.

For owner-device updates, follow [publishing/UPDATES.md](publishing/UPDATES.md)
and use `scripts/update-app.py` with an explicit serial. Test upgrade paths on
an emulator before installing a new version. Preserve the configured integration,
package/signing identity and persisted state. Never uninstall, clear data, change
signing keys, downgrade or substitute an unconfigured QA APK to bypass a failed
update. Missing private configuration is a packaging failure, not a reason to
reset owner state.

For changes to modeled UI behavior or linked UI documentation, use the repository
[Maintain UI contracts](.agents/skills/maintain-ui-contracts/SKILL.md) skill.
For contract reviews and semantic-completeness checks, use
[Audit UI contracts](.agents/skills/audit-ui-contracts/SKILL.md).
The pilot schema and scope are in [feature-specs/ui/README.md](feature-specs/ui/README.md).
