"""Classic initial basic feasible solutions for the transportation problem.

Three textbook methods, all operating on the same tableau representation:

- Northwest Corner: ignores costs entirely; fast, usually far from optimal.
- Least Cost (matrix minimum): greedy on cheapest remaining cell.
- Vogel's Approximation (VAM): penalty-driven; usually closest to optimal.

Each returns a :class:`Tableau` whose ``allocation`` maps ``(row, col)`` index
pairs to shipped quantities. Feed the result to :func:`solver.modi.modi_improve`
to reach a provably optimal solution.

Missing arcs are modelled with a big-M cost so the tableau stays rectangular;
:mod:`solver.modi` verifies no big-M cell carries flow in the final answer.
"""

from dataclasses import dataclass, field

from .models import ArcCost, DemandNode, SupplyNode

BIG_M = 10**9


@dataclass
class Tableau:
    """Rectangular transportation tableau plus a (possibly partial) allocation."""

    row_ids: list[str]
    col_ids: list[str]
    costs: list[list[int]]  # costs[r][c]; BIG_M where no arc exists
    supply: list[int]
    demand: list[int]
    allocation: dict[tuple[int, int], int] = field(default_factory=dict)

    def total_cost(self) -> int:
        return sum(
            self.costs[r][c] * qty for (r, c), qty in self.allocation.items()
        )

    def to_allocations(self) -> list[dict]:
        """Render as the row-dict format the CSV writers expect."""
        rows = []
        for (r, c), qty in sorted(self.allocation.items()):
            if qty > 0:
                rows.append(
                    {
                        "from_node": self.row_ids[r],
                        "to_node": self.col_ids[c],
                        "quantity": qty,
                        "unit_cost": self.costs[r][c],
                    }
                )
        return rows


def build_tableau(
    supply: list[SupplyNode], demand: list[DemandNode], arcs: list[ArcCost]
) -> Tableau:
    row_ids = [n.node_id for n in supply]
    col_ids = [n.node_id for n in demand]
    row_index = {node_id: i for i, node_id in enumerate(row_ids)}
    col_index = {node_id: j for j, node_id in enumerate(col_ids)}
    costs = [[BIG_M] * len(col_ids) for _ in row_ids]
    for arc in arcs:
        costs[row_index[arc.from_node]][col_index[arc.to_node]] = arc.cost
    return Tableau(
        row_ids=row_ids,
        col_ids=col_ids,
        costs=costs,
        supply=[n.amount for n in supply],
        demand=[n.amount for n in demand],
    )


def northwest_corner(tableau: Tableau) -> Tableau:
    remaining_supply = list(tableau.supply)
    remaining_demand = list(tableau.demand)
    allocation: dict[tuple[int, int], int] = {}
    r, c = 0, 0
    while r < len(remaining_supply) and c < len(remaining_demand):
        qty = min(remaining_supply[r], remaining_demand[c])
        allocation[(r, c)] = qty
        remaining_supply[r] -= qty
        remaining_demand[c] -= qty
        if remaining_supply[r] == 0 and r < len(remaining_supply) - 1:
            r += 1
        elif remaining_demand[c] == 0 and c < len(remaining_demand) - 1:
            c += 1
        else:
            # Last row/column: drain whichever direction is still open.
            if remaining_supply[r] == 0 and remaining_demand[c] == 0:
                break
            if remaining_supply[r] == 0:
                r += 1
            else:
                c += 1
    tableau.allocation = allocation
    return tableau


def least_cost(tableau: Tableau) -> Tableau:
    remaining_supply = list(tableau.supply)
    remaining_demand = list(tableau.demand)
    allocation: dict[tuple[int, int], int] = {}
    cells = sorted(
        (
            (tableau.costs[r][c], r, c)
            for r in range(len(remaining_supply))
            for c in range(len(remaining_demand))
        ),
    )
    for _, r, c in cells:
        qty = min(remaining_supply[r], remaining_demand[c])
        if qty > 0:
            allocation[(r, c)] = qty
            remaining_supply[r] -= qty
            remaining_demand[c] -= qty
    tableau.allocation = allocation
    return tableau


def vogel(tableau: Tableau) -> Tableau:
    """Vogel's Approximation Method: allocate where the regret of NOT taking the
    cheapest cell (difference between two smallest costs in a row/column) is
    largest."""
    remaining_supply = list(tableau.supply)
    remaining_demand = list(tableau.demand)
    active_rows = {r for r in range(len(remaining_supply)) if remaining_supply[r] > 0}
    active_cols = {c for c in range(len(remaining_demand)) if remaining_demand[c] > 0}
    allocation: dict[tuple[int, int], int] = {}

    while active_rows and active_cols:
        best = None  # (penalty, cost, r, c)
        for r in active_rows:
            row_costs = sorted(tableau.costs[r][c] for c in active_cols)
            penalty = (row_costs[1] - row_costs[0]) if len(row_costs) > 1 else row_costs[0]
            c = min(active_cols, key=lambda col: (tableau.costs[r][col], col))
            candidate = (penalty, -tableau.costs[r][c], r, c)
            if best is None or candidate > best:
                best = candidate
        for c in active_cols:
            col_costs = sorted(tableau.costs[r][c] for r in active_rows)
            penalty = (col_costs[1] - col_costs[0]) if len(col_costs) > 1 else col_costs[0]
            r = min(active_rows, key=lambda row: (tableau.costs[row][c], row))
            candidate = (penalty, -tableau.costs[r][c], r, c)
            if best is None or candidate > best:
                best = candidate

        _, _, r, c = best
        qty = min(remaining_supply[r], remaining_demand[c])
        allocation[(r, c)] = allocation.get((r, c), 0) + qty
        remaining_supply[r] -= qty
        remaining_demand[c] -= qty
        if remaining_supply[r] == 0:
            active_rows.discard(r)
        if remaining_demand[c] == 0:
            active_cols.discard(c)

    tableau.allocation = allocation
    return tableau


INITIAL_METHODS = {
    "northwest": northwest_corner,
    "least-cost": least_cost,
    "vam": vogel,
}
