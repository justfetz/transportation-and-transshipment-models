#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p out
javac -d out src/tm/*.java tests/*.java
java -cp out tm.tests.TestModels
java -cp out tm.tests.TestOptimalMethods
