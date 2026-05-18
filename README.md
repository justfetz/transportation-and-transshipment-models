# Transportation And Transshipment Models

Runnable Java, Python, and OR-Tools implementations for two classic network flow problems:

- `transportation`
- `transshipment`

The public intent of this repo is to show the progression from a readable greedy baseline to an optimizer-backed formulation.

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
