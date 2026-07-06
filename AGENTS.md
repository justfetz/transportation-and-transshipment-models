# AGENTS.md — rules for AI coding agents working in this repo

## What this repo is
A four-track showcase of the transportation and transshipment problems:
`python/` (stdlib only), `java/` (JDK only), `ortools-python/`, `ortools-java/`.
Educational clarity beats cleverness. Exact integer arithmetic beats floats.

## Invariants — do not break these
1. **Track parity.** A solver capability added to one baseline track (python/java)
   should be mirrored in the other, or the gap recorded in the root README and
   in `operations-research-algorithms/docs/implementation-matrix.md`.
2. **`python/` stays dependency-free** at runtime. pytest is the only dev dep.
   OR-Tools belongs in the `ortools-*` tracks only.
3. **CSV contracts are frozen.** Inputs: supply (`origin|source`, `supply|amount`),
   demand (`destination`, `demand|amount`), arcs (`from_node|origin`,
   `to_node|destination`, `cost`). Output header:
   `from_node,via_node,to_node,quantity,unit_cost`. Changing these breaks the
   run scripts, tests, and sibling repos that copy the pattern.
4. **Every user-facing failure must be actionable.** Raise
   `ProblemValidationError` (exit 2) or `InfeasibleProblemError` (exit 3) with a
   message naming the file/line/node — never let a bare KeyError/ValueError
   escape `main.py`.
5. **Optimal solvers must stay provably optimal.** Any change to
   `solver/modi.py` must keep `certify_optimal` passing for all initial methods,
   and MODI results must continue to match the OR-Tools LP costs.
6. **Ship both script flavors.** Any new `run-*.ps1` gets a `run-*.sh` twin and
   vice versa.

## How to verify your work
- `cd python && python -m pytest tests -q` (all green before any commit)
- `cd python && ./run.sh` (smoke)
- Java: `javac -d out src/tm/*.java tests/*.java && java -cp out tm.tests.TestModels`
- Full matrix: see `.github/workflows/ci.yml` — CI must pass.

## Out of scope for agents
- Do not edit files under `output/`; they are generated artifacts.
- Do not add web frameworks, databases, or services. This is a CLI/library repo.
- Do not rewrite history or force-push.
