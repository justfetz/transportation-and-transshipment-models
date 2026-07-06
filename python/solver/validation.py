"""Input validation for transportation and transshipment problems.

Every public function raises :class:`ProblemValidationError` with a message a
terminal user can act on, instead of leaking KeyError/ValueError from the guts
of the solver.
"""

from .models import ArcCost, DemandNode, SupplyNode

DUMMY_SUPPLY_ID = "DUMMY_SUPPLY"
DUMMY_DEMAND_ID = "DUMMY_DEMAND"


class ProblemValidationError(ValueError):
    """Raised when the problem definition is malformed or infeasible to state."""


def validate_transportation(
    supply: list[SupplyNode],
    demand: list[DemandNode],
    arcs: list[ArcCost],
    auto_balance: bool = False,
) -> tuple[list[SupplyNode], list[DemandNode], list[ArcCost]]:
    """Validate a transportation problem, optionally balancing it with a dummy node.

    Returns a (supply, demand, arcs) triple that is guaranteed balanced and
    internally consistent. When ``auto_balance`` is True and total supply and
    demand differ, a zero-cost dummy node absorbs the slack (the textbook
    trick); otherwise an unbalanced problem is rejected loudly.
    """
    _require_nonempty(supply, "supply")
    _require_nonempty(demand, "demand")
    _require_nonempty(arcs, "arcs")

    _require_unique_ids([n.node_id for n in supply], "supply")
    _require_unique_ids([n.node_id for n in demand], "demand")
    _require_nonnegative_amounts(supply, "supply")
    _require_nonnegative_amounts(demand, "demand")

    supply_ids = {n.node_id for n in supply}
    demand_ids = {n.node_id for n in demand}
    overlap = supply_ids & demand_ids
    if overlap:
        raise ProblemValidationError(
            f"Node id(s) {sorted(overlap)} appear as both supply and demand. "
            "Use distinct ids (or model it as a transshipment problem)."
        )

    seen_arcs: set[tuple[str, str]] = set()
    for arc in arcs:
        if arc.from_node not in supply_ids:
            raise ProblemValidationError(
                f"Arc {arc.from_node}->{arc.to_node}: '{arc.from_node}' is not a "
                f"declared supply node. Known supply nodes: {sorted(supply_ids)}."
            )
        if arc.to_node not in demand_ids:
            raise ProblemValidationError(
                f"Arc {arc.from_node}->{arc.to_node}: '{arc.to_node}' is not a "
                f"declared demand node. Known demand nodes: {sorted(demand_ids)}."
            )
        if arc.cost < 0:
            raise ProblemValidationError(
                f"Arc {arc.from_node}->{arc.to_node} has negative cost {arc.cost}. "
                "Costs must be >= 0."
            )
        key = (arc.from_node, arc.to_node)
        if key in seen_arcs:
            raise ProblemValidationError(
                f"Arc {arc.from_node}->{arc.to_node} is declared more than once."
            )
        seen_arcs.add(key)

    total_supply = sum(n.amount for n in supply)
    total_demand = sum(n.amount for n in demand)
    if total_supply != total_demand:
        if not auto_balance:
            raise ProblemValidationError(
                f"Problem is unbalanced: total supply {total_supply} != total "
                f"demand {total_demand}. Re-run with --auto-balance to add a "
                "zero-cost dummy node, or fix the input CSVs."
            )
        supply, demand, arcs = _balance_with_dummy(
            supply, demand, arcs, total_supply, total_demand
        )

    return supply, demand, arcs


def validate_transshipment(
    supply: list[SupplyNode],
    demand: list[DemandNode],
    arcs: list[ArcCost],
) -> set[str]:
    """Validate a transshipment problem. Returns the set of intermediate node ids."""
    _require_nonempty(supply, "supply")
    _require_nonempty(demand, "demand")
    _require_nonempty(arcs, "arcs")
    _require_unique_ids([n.node_id for n in supply], "supply")
    _require_unique_ids([n.node_id for n in demand], "demand")
    _require_nonnegative_amounts(supply, "supply")
    _require_nonnegative_amounts(demand, "demand")

    supply_ids = {n.node_id for n in supply}
    demand_ids = {n.node_id for n in demand}
    arc_nodes = {a.from_node for a in arcs} | {a.to_node for a in arcs}
    intermediates = arc_nodes - supply_ids - demand_ids

    for arc in arcs:
        if arc.cost < 0:
            raise ProblemValidationError(
                f"Arc {arc.from_node}->{arc.to_node} has negative cost {arc.cost}."
            )
        if arc.to_node in supply_ids and arc.to_node not in demand_ids:
            raise ProblemValidationError(
                f"Arc {arc.from_node}->{arc.to_node} flows INTO pure supply node "
                f"'{arc.to_node}'. Pure supply nodes cannot receive flow; declare "
                "it as an intermediate node if that is intended."
            )
        if arc.from_node in demand_ids and arc.from_node not in supply_ids:
            raise ProblemValidationError(
                f"Arc {arc.from_node}->{arc.to_node} flows OUT of pure demand node "
                f"'{arc.from_node}'. Pure demand nodes cannot send flow."
            )

    total_supply = sum(n.amount for n in supply)
    total_demand = sum(n.amount for n in demand)
    if total_supply < total_demand:
        raise ProblemValidationError(
            f"Infeasible: total supply {total_supply} < total demand {total_demand}."
        )
    return intermediates


def _balance_with_dummy(supply, demand, arcs, total_supply, total_demand):
    if total_supply > total_demand:
        slack = total_supply - total_demand
        demand = list(demand) + [DemandNode(DUMMY_DEMAND_ID, slack)]
        arcs = list(arcs) + [
            ArcCost(node.node_id, DUMMY_DEMAND_ID, 0) for node in supply
        ]
    else:
        slack = total_demand - total_supply
        supply = list(supply) + [SupplyNode(DUMMY_SUPPLY_ID, slack)]
        arcs = list(arcs) + [
            ArcCost(DUMMY_SUPPLY_ID, node.node_id, 0) for node in demand
        ]
    return supply, demand, arcs


def _require_nonempty(items, label):
    if not items:
        raise ProblemValidationError(f"No {label} rows were provided. Check the CSV.")


def _require_unique_ids(ids, label):
    seen = set()
    for node_id in ids:
        if not str(node_id).strip():
            raise ProblemValidationError(f"A {label} row has an empty node id.")
        if node_id in seen:
            raise ProblemValidationError(
                f"Duplicate {label} node id '{node_id}'. Node ids must be unique."
            )
        seen.add(node_id)


def _require_nonnegative_amounts(nodes, label):
    for node in nodes:
        if node.amount < 0:
            raise ProblemValidationError(
                f"{label.capitalize()} node '{node.node_id}' has negative amount "
                f"{node.amount}. Amounts must be >= 0."
            )
