# PLAN.md — remaining work (hand this to any coding agent)

Phase 1 (this commit) delivered, in the `python/` track: NW Corner / Least Cost /
VAM initial solutions, MODI optimality with certificate, exact transshipment via
reduction, validation layer, argparse CLI with --compare, run.sh scripts,
28-test pytest suite, GitHub Actions CI, AGENTS.md. Read AGENTS.md before
touching anything.

## Phase 1b — Java parity (DONE in this commit)
Delivered: InitialSolutions, ModiSolver (+certifyOptimal), Validation,
OptimalSolver (transshipment reduction), flagged Main, TestOptimalMethods,
run.sh/run-tests.sh; CI runs both test classes. Original spec was: InitialSolutions (northwest, leastCost,
vogel), ModiSolver with the same spanning-tree basis + loop pivot, validation
with actionable exceptions, a Main that accepts --method/--compare, and
TestModels coverage matching python/tests/test_optimal_methods.py case-for-case
(hand-verified 2x2 optimum = 49, sample optimum = 1020, transshipment = 520,
degenerate case = 20). CI's java job must stay green.

## Phase 1c — cross-track parity test
In ortools-python, add a test asserting solve_transportation_lp cost equals the
pure-python MODI cost on the shared /input fixtures (1020 and 520).

## Phase 2 — template rollout
Apply the same pattern (validation, run.sh, CI, AGENTS.md, README badge,
deeper tests) to: knapsack-and-greedy-algorithms,
python-cutting-stock-operations-research, truck-cubing-bin-packing,
multi-machine-interval-scheduling. Close the matrix gap: Java OR-Tools track
for cutting stock. Then update
operations-research-algorithms/docs/implementation-matrix.md.
