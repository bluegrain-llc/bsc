#!/usr/bin/env python3
"""Retired ad-hoc release entry point; official private candidates are built once by Actions."""
raise SystemExit('Private releases now use .github/workflows/candidate.yml after exact-source main CI. '
    'Prepare a version-and-changelog PR; see publishing/UPDATES.md. '
    'Install only the archived verified APK and pinned manifest through scripts/update-app.py.')
