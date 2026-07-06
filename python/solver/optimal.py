"""High-level entry points: exact solutions via initial method + MODI.

Also contains the classic transshipment -> transportation reduction: every
intermediate node is split into a supply-side and demand-side copy joined by a
zero-cost buffer of size B (total supply), which lets flow "pass through".
Shortest-path style multi-leg routes emerge naturally from the expanded model.
"""

from .initial_solutions import INITIAL_METHODS, Tableau, build_tableau
from .models import ArcCost, DemandNode, SupplyNode
from .modi import modi_improve
from .validation import validate_transportation, validate_transshipment

TRANSSHIP_SUFFIX_OUT = "__out"
TRANSSHIP_SUFFIX_IN = "__in"


def solve_transportation_optimal(
    supply: list[SupplyNode],
    demand: list[DemandNode],
    arcs: list[ArcCost],
    initial_method: str = "vam",
    auto_balance: bool = False,
) -> Tableau:
    supply, demand, arcs = validate_transportation(
        supply, demand, arcs, auto_balance=auto_balance
    )
    if initial_method not in INITIAL_METHODS:
        raise ValueError(
            f"Unknown initial method '{initial_method}'. "
            f"Choose from: {sorted(INITIAL_METHODS)}."
        )
    tableau = INITIAL_METHODS[initial_method](build_tableau(supply, demand, arcs))
    return modi_improve(tableau)


def solve_transportation_initial_only(
    supply: list[SupplyNode],
    demand: list[DemandNode],
    arcs: list[ArcCost],
    initial_method: str,
    auto_balance: bool = False,
) -> Tableau:
    """Run just the chosen heuristic, no MODI pass. Useful for teaching and for
    comparing method quality (see the README's method comparison)."""
    supply, demand, arcs = validate_transportation(
        supply, demand, arcs, auto_balance=auto_balance
    )
    return INITIAL_METHODS[initial_method](build_tableau(supply, demand, arcs))


def solve_transshipment_optimal(
    supply: list[SupplyNode],
    demand: list[DemandNode],
    arcs: list[ArcCost],
    initial_method: str = "vam",
) -> list[dict]:
    """Exact transshipment solution via reduction to a balanced transportation
    problem, returning per-arc flows (from_node, to_node, quantity, unit_cost)."""
    intermediates = validate_transshipment(supply, demand, arcs)
    buffer = sum(n.amount for n in supply)

    exp_supply = list(supply) + [
        SupplyNode(node + TRANSSHIP_SUFFIX_OUT, buffer) for node in sorted(intermediates)
    ]
    exp_demand = list(demand) + [
        DemandNode(node + TRANSSHIP_SUFFIX_IN, buffer) for node in sorted(intermediates)
    ]

    exp_arcs = []
    for arc in arcs:
        from_id = (
            arc.from_node + TRANSSHIP_SUFFIX_OUT
            if arc.from_node in intermediates
            else arc.from_node
        )
        to_id = (
            arc.to_node + TRANSSHIP_SUFFIX_IN
            if arc.to_node in intermediates
            else arc.to_node
        )
        exp_arcs.append(ArcCost(from_id, to_id, arc.cost))
    for node in sorted(intermediates):  # zero-cost self buffer: "stay put"
        exp_arcs.append(ArcCost(node + TRANSSHIP_SUFFIX_OUT, node + TRANSSHIP_SUFFIX_IN, 0))

    tableau = solve_transportation_optimal(
        exp_supply, exp_demand, exp_arcs,
        initial_method=initial_method,
        auto_balance=True,  # buffer expansion is balanced by construction w/ dummy for slack supply
    )

    flows = []
    for row in tableau.to_allocations():
        from_id = row["from_node"].removesuffix(TRANSSHIP_SUFFIX_OUT)
        to_id = row["to_node"].removesuffix(TRANSSHIP_SUFFIX_IN)
        if from_id == to_id:  # buffer self-arc, not a real shipment
            continue
        if "DUMMY" in row["from_node"] or "DUMMY" in row["to_node"]:
            continue
        flows.append(
            {
                "from_node": from_id,
                "to_node": to_id,
                "quantity": row["quantity"],
                "unit_cost": row["unit_cost"],
            }
        )
    return flows


def total_flow_cost(flows: list[dict]) -> int:
    return sum(row["quantity"] * row["unit_cost"] for row in flows)
