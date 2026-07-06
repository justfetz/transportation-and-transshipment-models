"""Cross-track parity: the OR-Tools LP and the pure-Python MODI track must
agree on optimal cost for the shared /input fixtures. If either drifts, one of
the two implementations has a bug."""

from pathlib import Path
import sys

TRACK_ROOT = Path(__file__).resolve().parents[1]
REPO_ROOT = TRACK_ROOT.parent
sys.path.append(str(TRACK_ROOT))
sys.path.append(str(REPO_ROOT / "python"))

from solver.io_utils import read_arcs, read_demand, read_supply  # ortools track
from solver.transport_lp import solve_transportation_lp
from solver.transshipment_lp import solve_transshipment_lp


def _lp_cost(allocations):
    return sum(item["quantity"] * item["unit_cost"] for item in allocations)


def _pure_python():
    """Import the sibling pure-python package under an alias to avoid the
    'solver' package name collision between tracks."""
    import importlib.util

    def load(name, relpath):
        spec = importlib.util.spec_from_file_location(name, REPO_ROOT / "python" / relpath)
        module = importlib.util.module_from_spec(spec)
        sys.modules[name] = module
        spec.loader.exec_module(module)
        return module

    pkg = type(sys)("pure_solver")
    pkg.__path__ = [str(REPO_ROOT / "python" / "solver")]
    sys.modules["pure_solver"] = pkg
    for mod in ["models", "validation", "initial_solutions", "modi", "optimal"]:
        load(f"pure_solver.{mod}", f"solver/{mod}.py")
    return sys.modules["pure_solver.optimal"]


def test_transportation_costs_match():
    base = REPO_ROOT / "input"
    supply = read_supply(base / "transport_supply.csv")
    demand = read_demand(base / "transport_demand.csv")
    arcs = read_arcs(base / "transport_costs.csv")

    lp_cost = _lp_cost(solve_transportation_lp(supply, demand, arcs))
    optimal = _pure_python()
    modi_cost = optimal.solve_transportation_optimal(supply, demand, arcs).total_cost()
    assert lp_cost == modi_cost == 1020


def test_transshipment_costs_match():
    base = REPO_ROOT / "input"
    supply = read_supply(base / "transshipment_supply.csv")
    demand = read_demand(base / "transshipment_demand.csv")
    arcs = read_arcs(base / "transshipment_arcs.csv")

    lp_cost = _lp_cost(solve_transshipment_lp(supply, demand, arcs))
    optimal = _pure_python()
    modi_flows = optimal.solve_transshipment_optimal(supply, demand, arcs)
    assert lp_cost == optimal.total_flow_cost(modi_flows) == 520
