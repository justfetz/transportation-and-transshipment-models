"""Test suite for the initial-solution methods, MODI, and the transshipment
reduction. Optimality is proven two ways: hand-verified totals on small
instances, and the LP-duality certificate (no negative reduced costs) on all."""

from pathlib import Path
import sys

import pytest

sys.path.append(str(Path(__file__).resolve().parents[1]))

from solver.initial_solutions import (
    INITIAL_METHODS,
    build_tableau,
    least_cost,
    northwest_corner,
    vogel,
)
from solver.io_utils import read_arcs, read_demand, read_supply
from solver.models import ArcCost, DemandNode, SupplyNode
from solver.modi import InfeasibleProblemError, certify_optimal, modi_improve
from solver.optimal import (
    solve_transportation_initial_only,
    solve_transportation_optimal,
    solve_transshipment_optimal,
    total_flow_cost,
)
from solver.validation import (
    DUMMY_DEMAND_ID,
    ProblemValidationError,
    validate_transportation,
)

INPUT_DIR = Path(__file__).resolve().parents[2] / "input"


# --- fixtures -----------------------------------------------------------------

def tiny_problem():
    """2x2 with a hand-verified optimum of 49 (A->Y 10, B->X 12, B->Y 3)."""
    supply = [SupplyNode("A", 10), SupplyNode("B", 15)]
    demand = [DemandNode("X", 12), DemandNode("Y", 13)]
    arcs = [
        ArcCost("A", "X", 9), ArcCost("A", "Y", 1),
        ArcCost("B", "X", 1), ArcCost("B", "Y", 9),
    ]
    return supply, demand, arcs


def sample_problem():
    return (
        read_supply(INPUT_DIR / "transport_supply.csv"),
        read_demand(INPUT_DIR / "transport_demand.csv"),
        read_arcs(INPUT_DIR / "transport_costs.csv"),
    )


def feasible(tableau, supply, demand):
    shipped_out = {node_id: 0 for node_id in tableau.row_ids}
    shipped_in = {node_id: 0 for node_id in tableau.col_ids}
    for row in tableau.to_allocations():
        shipped_out[row["from_node"]] += row["quantity"]
        shipped_in[row["to_node"]] += row["quantity"]
    return (
        all(shipped_out[n.node_id] == n.amount for n in supply)
        and all(shipped_in[n.node_id] == n.amount for n in demand)
    )


# --- initial solution methods ---------------------------------------------------

@pytest.mark.parametrize("method", [northwest_corner, least_cost, vogel])
def test_initial_methods_are_feasible(method):
    supply, demand, arcs = sample_problem()
    tableau = method(build_tableau(supply, demand, arcs))
    assert feasible(tableau, supply, demand)


def test_northwest_corner_ignores_costs():
    supply, demand, arcs = tiny_problem()
    tableau = northwest_corner(build_tableau(supply, demand, arcs))
    # NW corner ships A->X first regardless of its terrible cost.
    assert tableau.allocation[(0, 0)] == 10
    assert tableau.total_cost() == 209


def test_vam_beats_or_ties_northwest_on_sample():
    supply, demand, arcs = sample_problem()
    nw = northwest_corner(build_tableau(supply, demand, arcs)).total_cost()
    vm = vogel(build_tableau(supply, demand, arcs)).total_cost()
    assert vm <= nw


# --- MODI --------------------------------------------------------------------

@pytest.mark.parametrize("method_name", sorted(INITIAL_METHODS))
def test_modi_reaches_hand_verified_optimum_from_any_start(method_name):
    supply, demand, arcs = tiny_problem()
    tableau = solve_transportation_optimal(supply, demand, arcs, method_name)
    assert tableau.total_cost() == 49
    assert feasible(tableau, supply, demand)


@pytest.mark.parametrize("method_name", sorted(INITIAL_METHODS))
def test_modi_certificate_on_sample_problem(method_name):
    supply, demand, arcs = sample_problem()
    tableau = solve_transportation_optimal(supply, demand, arcs, method_name)
    assert certify_optimal(tableau)
    assert feasible(tableau, supply, demand)


def test_all_starts_converge_to_same_optimal_cost():
    supply, demand, arcs = sample_problem()
    costs = {
        name: solve_transportation_optimal(supply, demand, arcs, name).total_cost()
        for name in INITIAL_METHODS
    }
    assert len(set(costs.values())) == 1, costs


def test_modi_never_worse_than_its_initial_solution():
    supply, demand, arcs = sample_problem()
    for name in INITIAL_METHODS:
        initial = solve_transportation_initial_only(supply, demand, arcs, name)
        improved = solve_transportation_optimal(supply, demand, arcs, name)
        assert improved.total_cost() <= initial.total_cost()


def test_degenerate_problem_still_solves():
    # Equal supply/demand splits force a degenerate basis (< m+n-1 positive cells).
    supply = [SupplyNode("A", 10), SupplyNode("B", 10)]
    demand = [DemandNode("X", 10), DemandNode("Y", 10)]
    arcs = [
        ArcCost("A", "X", 1), ArcCost("A", "Y", 8),
        ArcCost("B", "X", 8), ArcCost("B", "Y", 1),
    ]
    tableau = solve_transportation_optimal(supply, demand, arcs, "northwest")
    assert tableau.total_cost() == 20
    assert certify_optimal(tableau)


def test_missing_arc_infeasibility_is_reported():
    supply = [SupplyNode("A", 5), SupplyNode("B", 5)]
    demand = [DemandNode("X", 5), DemandNode("Y", 5)]
    arcs = [ArcCost("A", "X", 1), ArcCost("B", "X", 1)]  # nothing can reach Y
    with pytest.raises(InfeasibleProblemError):
        solve_transportation_optimal(supply, demand, arcs, "vam")


# --- validation ----------------------------------------------------------------

def test_unbalanced_rejected_without_auto_balance():
    supply = [SupplyNode("A", 100)]
    demand = [DemandNode("X", 60)]
    arcs = [ArcCost("A", "X", 2)]
    with pytest.raises(ProblemValidationError, match="unbalanced"):
        validate_transportation(supply, demand, arcs)


def test_auto_balance_adds_dummy_and_solves():
    supply = [SupplyNode("A", 100)]
    demand = [DemandNode("X", 60)]
    arcs = [ArcCost("A", "X", 2)]
    s2, d2, a2 = validate_transportation(supply, demand, arcs, auto_balance=True)
    assert any(n.node_id == DUMMY_DEMAND_ID and n.amount == 40 for n in d2)
    tableau = solve_transportation_optimal(supply, demand, arcs, "vam", auto_balance=True)
    real = [r for r in tableau.to_allocations() if DUMMY_DEMAND_ID not in r["to_node"]]
    assert sum(r["quantity"] for r in real) == 60
    assert sum(r["quantity"] * r["unit_cost"] for r in real) == 120


def test_unknown_arc_endpoint_is_friendly():
    supply = [SupplyNode("A", 5)]
    demand = [DemandNode("X", 5)]
    arcs = [ArcCost("A", "TYPO", 1)]
    with pytest.raises(ProblemValidationError, match="TYPO"):
        validate_transportation(supply, demand, arcs)


def test_duplicate_and_negative_inputs_rejected():
    with pytest.raises(ProblemValidationError, match="Duplicate"):
        validate_transportation(
            [SupplyNode("A", 5), SupplyNode("A", 5)],
            [DemandNode("X", 10)],
            [ArcCost("A", "X", 1)],
        )
    with pytest.raises(ProblemValidationError, match="negative"):
        validate_transportation(
            [SupplyNode("A", -5)], [DemandNode("X", -5)], [ArcCost("A", "X", 1)]
        )


# --- transshipment ---------------------------------------------------------------

def test_transshipment_optimal_on_sample():
    flows = solve_transshipment_optimal(
        read_supply(INPUT_DIR / "transshipment_supply.csv"),
        read_demand(INPUT_DIR / "transshipment_demand.csv"),
        read_arcs(INPUT_DIR / "transshipment_arcs.csv"),
    )
    delivered = {}
    for flow in flows:
        delivered[flow["to_node"]] = delivered.get(flow["to_node"], 0) + flow["quantity"]
    assert delivered["M1"] == 20 and delivered["M2"] == 30 and delivered["M3"] == 30
    # Hand-traced optimum on the sample network:
    # P1->H1 (3): 20 for M1 via H1 (4) = 20*7
    # P2->H2 (2): 30 for M2 via H2 (3) = 30*5, and P1->H2? P1->H2 costs 5...
    # cheapest routes: M1: P1-H1-M1=7 | M2: P2-H2-M2=5 | M3: P2-H2-M3=6, P1-H2-M3=9, P1-H1-M3=8
    # P2 has 35: give M2 30 via H2 (5) and M3 5 via H2 (6); P1 45: M1 20 via H1 (7), M3 25 via H1 (8)
    # cost = 150 + 30 + 140 + 200 = 520
    assert total_flow_cost(flows) == 520


def test_transshipment_beats_or_ties_greedy():
    from solver.transshipment import solve_transshipment_greedy
    supply = read_supply(INPUT_DIR / "transshipment_supply.csv")
    demand = read_demand(INPUT_DIR / "transshipment_demand.csv")
    arcs = read_arcs(INPUT_DIR / "transshipment_arcs.csv")
    greedy_cost = total_flow_cost(solve_transshipment_greedy(supply, demand, arcs))
    optimal_cost = total_flow_cost(solve_transshipment_optimal(supply, demand, arcs))
    assert optimal_cost <= greedy_cost


def test_transshipment_direct_arcs_supported():
    # Direct supply->demand arc alongside hub routes; optimum should use it.
    supply = [SupplyNode("P", 10)]
    demand = [DemandNode("M", 10)]
    arcs = [
        ArcCost("P", "H", 5), ArcCost("H", "M", 5),  # via hub: 10
        ArcCost("P", "M", 3),                          # direct: 3
    ]
    flows = solve_transshipment_optimal(supply, demand, arcs)
    assert flows == [{"from_node": "P", "to_node": "M", "quantity": 10, "unit_cost": 3}]


# --- CSV / CLI ------------------------------------------------------------------

def test_missing_file_is_friendly(tmp_path):
    with pytest.raises(ProblemValidationError, match="not found"):
        read_supply(tmp_path / "nope.csv")


def test_bad_number_reports_file_and_line(tmp_path):
    bad = tmp_path / "transport_supply.csv"
    bad.write_text("origin,supply\nS1,ten\n", encoding="utf-8")
    with pytest.raises(ProblemValidationError, match="line 2"):
        read_supply(bad)


def test_cli_end_to_end(tmp_path, capsys):
    sys.path.append(str(Path(__file__).resolve().parents[1]))
    import main as cli

    out = tmp_path / "plan.csv"
    code = cli.main([
        "transportation", "--input-dir", str(INPUT_DIR),
        "--method", "vam", "--output", str(out),
    ])
    assert code == 0
    assert "optimal cost" in capsys.readouterr().out
    assert out.exists() and out.read_text().startswith("from_node,")


def test_cli_validation_exit_code(tmp_path, capsys):
    import main as cli

    (tmp_path / "transport_supply.csv").write_text("origin,supply\nA,100\n")
    (tmp_path / "transport_demand.csv").write_text("destination,demand\nX,60\n")
    (tmp_path / "transport_costs.csv").write_text("origin,destination,cost\nA,X,2\n")
    code = cli.main(["transportation", "--input-dir", str(tmp_path)])
    assert code == 2
    assert "unbalanced" in capsys.readouterr().err
