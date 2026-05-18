from pathlib import Path
import sys

sys.path.append(str(Path(__file__).resolve().parents[1]))

from solver.io_utils import read_arcs, read_demand, read_supply
from solver.transportation import solve_transportation_greedy
from solver.transshipment import solve_transshipment_greedy


def test_transportation_sample():
    base = Path(__file__).resolve().parents[2] / "input"
    allocations = solve_transportation_greedy(
        read_supply(base / "transport_supply.csv"),
        read_demand(base / "transport_demand.csv"),
        read_arcs(base / "transport_costs.csv"),
    )
    assert sum(item["quantity"] for item in allocations) == 125


def test_transshipment_sample():
    base = Path(__file__).resolve().parents[2] / "input"
    allocations = solve_transshipment_greedy(
        read_supply(base / "transshipment_supply.csv"),
        read_demand(base / "transshipment_demand.csv"),
        read_arcs(base / "transshipment_arcs.csv"),
    )
    assert sum(item["quantity"] for item in allocations) == 80
