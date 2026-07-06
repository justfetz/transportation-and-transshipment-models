#!/usr/bin/env bash
# Solve both sample problems from any Linux/macOS terminal.
set -euo pipefail
cd "$(dirname "$0")"
python3 main.py transportation --input-dir ../input --compare --output ../output/transport_plan_python.csv
python3 main.py transshipment  --input-dir ../input --output ../output/transshipment_plan_python.csv
