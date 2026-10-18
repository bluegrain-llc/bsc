#!/usr/bin/env python3
"""Run the pinned wrapper with bounded hosted-runner memory and compiler concurrency."""
import subprocess
import sys
from common import gradle
raise SystemExit(subprocess.call(list(map(str, gradle(*sys.argv[1:])))))
