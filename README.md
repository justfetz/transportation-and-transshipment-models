# Transportation And Transshipment Models

![CI](https://github.com/justfetz/transportation-and-transshipment-models/actions/workflows/ci.yml/badge.svg)

Runnable Java, Python, and OR-Tools implementations for two classic network flow problems:

- `transportation`
- `transshipment`

The public intent of this repo is to show the progression from a readable greedy baseline to an optimizer-backed formulation.


## Solution methods (pure Python and pure Java tracks)

Both baseline tracks now implement the full classic toolkit, not just a greedy baseline:

| Method | Type | Guarantee | Typical quality |
| --- | --- | --- | --- |
| Northwest Corner | initial solution | feasible only | worst (ignores costs) |
| Least Cost | initial solution | feasible only | good |
| Vogel's Approximation (VAM) | initial solution | feasible only | best heuristic |
| MODI (u-v method) | improvement | **provably optimal** | matches the LP |
| Greedy (legacy) | heuristic | feasible only | kept for comparison |

Transshipment is solved exactly by the textbook reduction to a balanced
transportation problem (node splitting with a zero-cost buffer), then MODI.
Direct supply-to-demand arcs and unbalanced problems (via `--auto-balance`)
are supported, and infeasible networks fail with a clear message instead of a
short answer.

## Run it from your terminal

```bash
cd python

# Solve to optimality (VAM start, MODI improvement)
python3 main.py transportation --input-dir ../input --method vam

# See how the classic methods stack up on your data
python3 main.py transportation --input-dir ../input --compare
# method          initial cost  gap vs optimal
# northwest               1245             225
# least-cost              1035              15
# vam                     1020               0
# optimal                 1020               0

# Transshipment network, write flows to CSV
python3 main.py transshipment --input-dir ../input --output flows.csv
```

Bring your own problem: drop CSVs with the documented headers into any
directory and point `--input-dir` at it. Bad input fails fast with the file,
line, and fix (exit code 2); infeasible networks report the missing routes
(exit code 3).

Linux/macOS: `./run.sh` and `./run-tests.sh`. Windows: the existing `.ps1` scripts.

## Included models

### Transportation

Ship supply from origins to destinations while satisfying demand and minimizing total cost.

Tracks:

- Java greedy least-cost allocator
- Python greedy least-cost allocator
- Python OR-Tools linear optimization model

### Transshipment

Move flow from supply nodes through optional intermediate hubs to destination nodes while respecting flow balance and minimizing total cost.

Tracks:

- Java greedy route allocator
- Python greedy route allocator
- Python OR-Tools linear optimization model

## Repository layout

```text
transportation-and-transshipment-models/
  input/
  output/
  docs/
  java/
  python/
  ortools-python/
```

## Reproducible commands

Java:

```powershell
cd java
.\run-java.ps1
.\run-java-tests.ps1
```

Python:

```powershell
cd python
.\run-python.ps1
python -m pytest tests\test_models.py
```

OR-Tools Python:

```powershell
cd ortools-python
.\run-ortools-python.ps1
python -m pytest tests\test_ortools_models.py
```

Java OR-Tools:

```powershell
cd ortools-java
.\run-ortools-java.ps1
.\run-ortools-java-tests.ps1
```

Run all:

```powershell
.\run-all.ps1
```

## Sample inputs

- [`input/transport_supply.csv`](./input/transport_supply.csv)
- [`input/transport_demand.csv`](./input/transport_demand.csv)
- [`input/transport_costs.csv`](./input/transport_costs.csv)
- [`input/transshipment_supply.csv`](./input/transshipment_supply.csv)
- [`input/transshipment_demand.csv`](./input/transshipment_demand.csv)
- [`input/transshipment_arcs.csv`](./input/transshipment_arcs.csv)

## Verified outputs

- [`output/transport_plan_java.csv`](./output/transport_plan_java.csv)
- [`output/transport_plan_python.csv`](./output/transport_plan_python.csv)
- [`output/transport_plan_ortools_java.csv`](./output/transport_plan_ortools_java.csv)
- [`output/transport_plan_ortools_python.csv`](./output/transport_plan_ortools_python.csv)
- [`output/transshipment_plan_java.csv`](./output/transshipment_plan_java.csv)
- [`output/transshipment_plan_python.csv`](./output/transshipment_plan_python.csv)
- [`output/transshipment_plan_ortools_java.csv`](./output/transshipment_plan_ortools_java.csv)
- [`output/transshipment_plan_ortools_python.csv`](./output/transshipment_plan_ortools_python.csv)

## Next steps

1. Add Vogel-style or northwest-corner style baseline comparisons.
2. Add capacity-constrained arcs and hub throughput limits.
3. Add integer arc decisions and fixed-charge variants.
