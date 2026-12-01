#!/usr/bin/env python3
"""Require the full successful matrix from the exact triggering main push."""
import os
from release import successful_run

successful_run(os.environ['CI_RUN'], os.environ['SOURCE_SHA'], 'ci.yml', extended=True)
print('Reusing complete extended compatibility evidence from the exact main source.')
