"""MODI (u-v) method: improve any initial basic feasible solution to optimality.

Given a Tableau with an initial allocation (from Northwest Corner, Least Cost,
or VAM), this iteratively:

1. builds a spanning-tree basis (padding zero-allocation cells if degenerate),
2. solves for the dual potentials u (rows) and v (columns),
3. computes reduced costs c_ij - u_i - v_j for non-basic cells,
4. if any reduced cost is negative, pivots flow around the unique closed loop
   through that cell and repeats; otherwise the solution is provably optimal
   (LP complementary slackness), which :func:`certify_optimal` re-checks.

Pure standard library; integer arithmetic throughout, so results are exact.
"""

from .initial_solutions import BIG_M, Tableau

MAX_ITERATIONS = 10_000


class InfeasibleProblemError(RuntimeError):
    """Raised when demand cannot be met with the declared arcs."""


def modi_improve(tableau: Tableau) -> Tableau:
    m, n = len(tableau.row_ids), len(tableau.col_ids)
    basis = _build_spanning_basis(tableau, m, n)

    for _ in range(MAX_ITERATIONS):
        u, v = _solve_potentials(tableau, basis, m, n)
        entering = _most_negative_cell(tableau, basis, u, v, m, n)
        if entering is None:
            break
        loop = _find_loop(basis, entering)
        _pivot(tableau, basis, loop)
    else:
        raise RuntimeError("MODI did not converge; please report this input.")

    _reject_big_m_flow(tableau)
    tableau.allocation = {cell: qty for cell, qty in tableau.allocation.items() if qty > 0}
    return tableau


def certify_optimal(tableau: Tableau) -> bool:
    """Independent optimality certificate: rebuild potentials from the current
    positive cells and confirm no cell prices out negative. Used by tests."""
    m, n = len(tableau.row_ids), len(tableau.col_ids)
    basis = _build_spanning_basis(tableau, m, n)
    u, v = _solve_potentials(tableau, basis, m, n)
    return _most_negative_cell(tableau, basis, u, v, m, n) is None


def _build_spanning_basis(tableau: Tableau, m: int, n: int) -> set[tuple[int, int]]:
    """Return an acyclic basis of exactly m + n - 1 cells containing every
    positive-allocation cell, padding with zero-allocation cells when the
    solution is degenerate."""
    basis = {cell for cell, qty in tableau.allocation.items() if qty > 0}
    parent = list(range(m + n))

    def find(x: int) -> int:
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    def union(a: int, b: int) -> bool:
        ra, rb = find(a), find(b)
        if ra == rb:
            return False
        parent[ra] = rb
        return True

    kept: set[tuple[int, int]] = set()
    for r, c in sorted(basis):
        if union(r, m + c):
            kept.add((r, c))
        # A positive cell closing a cycle is redundant for the tree; it can
        # only happen with alternate optima and is safe to leave non-basic.

    if len(kept) < m + n - 1:
        candidates = sorted(
            ((tableau.costs[r][c], r, c) for r in range(m) for c in range(n)
             if (r, c) not in kept),
        )
        for _, r, c in candidates:
            if len(kept) == m + n - 1:
                break
            if union(r, m + c):
                kept.add((r, c))
                tableau.allocation.setdefault((r, c), 0)
    return kept


def _solve_potentials(tableau, basis, m, n):
    u = [None] * m
    v = [None] * n
    u[0] = 0
    frontier = [("u", 0)]
    by_row: dict[int, list[int]] = {}
    by_col: dict[int, list[int]] = {}
    for r, c in basis:
        by_row.setdefault(r, []).append(c)
        by_col.setdefault(c, []).append(r)
    while frontier:
        kind, idx = frontier.pop()
        if kind == "u":
            for c in by_row.get(idx, []):
                if v[c] is None:
                    v[c] = tableau.costs[idx][c] - u[idx]
                    frontier.append(("v", c))
        else:
            for r in by_col.get(idx, []):
                if u[r] is None:
                    u[r] = tableau.costs[r][idx] - v[idx]
                    frontier.append(("u", r))
    # Basis is a spanning tree, so everything is reachable.
    return u, v


def _most_negative_cell(tableau, basis, u, v, m, n):
    best = None
    best_value = 0
    for r in range(m):
        for c in range(n):
            if (r, c) in basis:
                continue
            reduced = tableau.costs[r][c] - u[r] - v[c]
            if reduced < best_value:
                best_value = reduced
                best = (r, c)
    return best


def _find_loop(basis, entering):
    """Find the unique closed loop through ``entering`` whose corners otherwise
    lie in the basis, alternating horizontal and vertical moves."""
    cells = basis | {entering}
    by_row: dict[int, set[int]] = {}
    by_col: dict[int, set[int]] = {}
    for r, c in cells:
        by_row.setdefault(r, set()).add(c)
        by_col.setdefault(c, set()).add(r)

    start = entering
    path = [start]

    def search(cell, move_horizontal, visited):
        r, c = cell
        if move_horizontal:
            for c2 in by_row.get(r, ()):  # move along the row
                nxt = (r, c2)
                if nxt == start and len(path) >= 4:
                    return True
                if c2 != c and nxt not in visited:
                    path.append(nxt)
                    if search(nxt, False, visited | {nxt}):
                        return True
                    path.pop()
        else:
            for r2 in by_col.get(c, ()):  # move along the column
                nxt = (r2, c)
                if nxt == start and len(path) >= 4:
                    return True
                if r2 != r and nxt not in visited:
                    path.append(nxt)
                    if search(nxt, True, visited | {nxt}):
                        return True
                    path.pop()
        return False

    if not search(start, True, {start}) and not search(start, False, {start}):
        raise RuntimeError("No pivot loop found; basis is not a spanning tree.")
    return path


def _pivot(tableau, basis, loop):
    minus_cells = loop[1::2]
    theta = min(tableau.allocation.get(cell, 0) for cell in minus_cells)
    for i, cell in enumerate(loop):
        delta = theta if i % 2 == 0 else -theta
        tableau.allocation[cell] = tableau.allocation.get(cell, 0) + delta

    basis.add(loop[0])
    for cell in minus_cells:
        if tableau.allocation.get(cell, 0) == 0:
            basis.discard(cell)
            tableau.allocation.pop(cell, None)
            break  # remove exactly one leaving cell to keep m+n-1 basis size


def _reject_big_m_flow(tableau):
    offenders = [
        (tableau.row_ids[r], tableau.col_ids[c])
        for (r, c), qty in tableau.allocation.items()
        if qty > 0 and tableau.costs[r][c] >= BIG_M
    ]
    if offenders:
        pretty = ", ".join(f"{a}->{b}" for a, b in offenders)
        raise InfeasibleProblemError(
            "Problem is infeasible with the declared arcs: flow was forced onto "
            f"non-existent route(s) {pretty}. Add arcs or adjust supply/demand."
        )
