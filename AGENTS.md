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
