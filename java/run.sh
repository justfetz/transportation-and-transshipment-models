#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p out ../output
javac -d out src/tm/*.java tests/*.java
java -cp out tm.Main ../input ../output/transport_plan_java.csv ../output/transshipment_plan_java.csv --compare
