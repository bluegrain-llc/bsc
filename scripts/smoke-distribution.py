#!/usr/bin/env python3
"""Legacy installation entry point, routed through the verified release updater."""
from pathlib import Path
import os
import sys
root = Path(__file__).resolve().parents[1]
os.execv(sys.executable, [sys.executable, str(root / 'scripts/update-app.py'), *sys.argv[1:]])
