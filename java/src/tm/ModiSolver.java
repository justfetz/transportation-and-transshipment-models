package tm;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import tm.Tableau.Cell;

/** MODI (u-v) improvement to provable optimality. Mirrors python/solver/modi.py:
 *  spanning-tree basis with degeneracy padding, dual potentials, most negative
 *  reduced cost, loop pivot. Integer arithmetic throughout. */
public final class ModiSolver {
    private static final int MAX_ITERATIONS = 10_000;

    private ModiSolver() { }

    public static Tableau improve(Tableau tableau) {
        int m = tableau.rowCount();
        int n = tableau.colCount();
        Set<Cell> basis = buildSpanningBasis(tableau, m, n);

        int iterations = 0;
        while (true) {
            if (++iterations > MAX_ITERATIONS) {
                throw new IllegalStateException("MODI did not converge; please report this input.");
            }
            long[][] potentials = solvePotentials(tableau, basis, m, n);
            Cell entering = mostNegativeCell(tableau, basis, potentials[0], potentials[1], m, n);
            if (entering == null) break;
            List<Cell> loop = findLoop(basis, entering);
            pivot(tableau, basis, loop);
        }

        rejectBigMFlow(tableau);
        tableau.allocation().entrySet().removeIf(entry -> entry.getValue() <= 0);
        return tableau;
    }

    /** Independent optimality certificate used by the tests. */
    public static boolean certifyOptimal(Tableau tableau) {
        int m = tableau.rowCount();
        int n = tableau.colCount();
        Set<Cell> basis = buildSpanningBasis(tableau, m, n);
        long[][] potentials = solvePotentials(tableau, basis, m, n);
        return mostNegativeCell(tableau, basis, potentials[0], potentials[1], m, n) == null;
    }

    private static Set<Cell> buildSpanningBasis(Tableau tableau, int m, int n) {
        int[] parent = new int[m + n];
        for (int i = 0; i < parent.length; i++) parent[i] = i;

        Set<Cell> kept = new HashSet<>();
        for (Cell cell : new TreeSet<>(tableau.allocation().keySet())) {
            if (tableau.allocation().get(cell) > 0 && union(parent, cell.row(), m + cell.col())) {
                kept.add(cell);
            }
        }
        if (kept.size() < m + n - 1) {
            List<long[]> candidates = new ArrayList<>();
            for (int r = 0; r < m; r++) {
                for (int c = 0; c < n; c++) {
                    if (!kept.contains(new Cell(r, c))) candidates.add(new long[] { tableau.cost(r, c), r, c });
                }
            }
            candidates.sort((a, b) -> {
                int byCost = Long.compare(a[0], b[0]);
                if (byCost != 0) return byCost;
                int byRow = Long.compare(a[1], b[1]);
                return byRow != 0 ? byRow : Long.compare(a[2], b[2]);
            });
            for (long[] candidate : candidates) {
                if (kept.size() == m + n - 1) break;
                int r = (int) candidate[1];
                int c = (int) candidate[2];
                if (union(parent, r, m + c)) {
                    Cell cell = new Cell(r, c);
                    kept.add(cell);
                    tableau.allocation().putIfAbsent(cell, 0);
                }
            }
        }
        return kept;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static boolean union(int[] parent, int a, int b) {
        int rootA = find(parent, a);
        int rootB = find(parent, b);
        if (rootA == rootB) return false;
        parent[rootA] = rootB;
        return true;
    }

    private static long[][] solvePotentials(Tableau tableau, Set<Cell> basis, int m, int n) {
        Long[] u = new Long[m];
        Long[] v = new Long[n];
        u[0] = 0L;
        Map<Integer, List<Integer>> byRow = new HashMap<>();
        Map<Integer, List<Integer>> byCol = new HashMap<>();
        for (Cell cell : basis) {
            byRow.computeIfAbsent(cell.row(), key -> new ArrayList<>()).add(cell.col());
            byCol.computeIfAbsent(cell.col(), key -> new ArrayList<>()).add(cell.row());
        }
        Deque<int[]> frontier = new ArrayDeque<>();
        frontier.push(new int[] { 0, 0 }); // {kind: 0=row, index}
        while (!frontier.isEmpty()) {
            int[] node = frontier.pop();
            if (node[0] == 0) {
                for (int c : byRow.getOrDefault(node[1], List.of())) {
                    if (v[c] == null) {
                        v[c] = tableau.cost(node[1], c) - u[node[1]];
                        frontier.push(new int[] { 1, c });
                    }
                }
            } else {
                for (int r : byCol.getOrDefault(node[1], List.of())) {
                    if (u[r] == null) {
                        u[r] = tableau.cost(r, node[1]) - v[node[1]];
                        frontier.push(new int[] { 0, r });
                    }
                }
            }
        }
        long[] uOut = new long[m];
        long[] vOut = new long[n];
        for (int r = 0; r < m; r++) uOut[r] = u[r];
        for (int c = 0; c < n; c++) vOut[c] = v[c];
        return new long[][] { uOut, vOut };
    }

    private static Cell mostNegativeCell(Tableau tableau, Set<Cell> basis, long[] u, long[] v, int m, int n) {
        Cell best = null;
        long bestValue = 0;
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                Cell cell = new Cell(r, c);
                if (basis.contains(cell)) continue;
                long reduced = tableau.cost(r, c) - u[r] - v[c];
                if (reduced < bestValue) {
                    bestValue = reduced;
                    best = cell;
                }
            }
        }
        return best;
    }

    private static List<Cell> findLoop(Set<Cell> basis, Cell entering) {
        Map<Integer, Set<Integer>> byRow = new HashMap<>();
        Map<Integer, Set<Integer>> byCol = new HashMap<>();
        Set<Cell> cells = new HashSet<>(basis);
        cells.add(entering);
        for (Cell cell : cells) {
            byRow.computeIfAbsent(cell.row(), key -> new HashSet<>()).add(cell.col());
            byCol.computeIfAbsent(cell.col(), key -> new HashSet<>()).add(cell.row());
        }
        List<Cell> path = new ArrayList<>();
        path.add(entering);
        Set<Cell> visited = new HashSet<>();
        visited.add(entering);
        if (search(entering, entering, true, byRow, byCol, path, visited)
            || search(entering, entering, false, byRow, byCol, path, visited)) {
            return path;
        }
        throw new IllegalStateException("No pivot loop found; basis is not a spanning tree.");
    }

    private static boolean search(Cell start, Cell current, boolean horizontal,
                                  Map<Integer, Set<Integer>> byRow, Map<Integer, Set<Integer>> byCol,
                                  List<Cell> path, Set<Cell> visited) {
        if (horizontal) {
            for (int c : byRow.getOrDefault(current.row(), Set.of())) {
                Cell next = new Cell(current.row(), c);
                if (next.equals(start) && path.size() >= 4) return true;
                if (c != current.col() && !visited.contains(next)) {
                    path.add(next);
                    visited.add(next);
                    if (search(start, next, false, byRow, byCol, path, visited)) return true;
                    path.remove(path.size() - 1);
                    visited.remove(next);
                }
            }
        } else {
            for (int r : byCol.getOrDefault(current.col(), Set.of())) {
                Cell next = new Cell(r, current.col());
                if (next.equals(start) && path.size() >= 4) return true;
                if (r != current.row() && !visited.contains(next)) {
                    path.add(next);
                    visited.add(next);
                    if (search(start, next, true, byRow, byCol, path, visited)) return true;
                    path.remove(path.size() - 1);
                    visited.remove(next);
                }
            }
        }
        return false;
    }

    private static void pivot(Tableau tableau, Set<Cell> basis, List<Cell> loop) {
        int theta = Integer.MAX_VALUE;
        for (int i = 1; i < loop.size(); i += 2) {
            theta = Math.min(theta, tableau.allocation().getOrDefault(loop.get(i), 0));
        }
        for (int i = 0; i < loop.size(); i++) {
            int delta = i % 2 == 0 ? theta : -theta;
            tableau.allocation().merge(loop.get(i), delta, Integer::sum);
        }
        basis.add(loop.get(0));
        for (int i = 1; i < loop.size(); i += 2) {
            Cell cell = loop.get(i);
            if (tableau.allocation().getOrDefault(cell, 0) == 0) {
                basis.remove(cell);
                tableau.allocation().remove(cell);
                break; // remove exactly one leaving cell to keep m+n-1 basis size
            }
        }
    }

    private static void rejectBigMFlow(Tableau tableau) {
        List<String> offenders = new ArrayList<>();
        for (Map.Entry<Cell, Integer> entry : tableau.allocation().entrySet()) {
            Cell cell = entry.getKey();
            if (entry.getValue() > 0 && tableau.cost(cell.row(), cell.col()) >= Tableau.BIG_M) {
                offenders.add(tableau.rowId(cell.row()) + "->" + tableau.colId(cell.col()));
            }
        }
        if (!offenders.isEmpty()) {
            throw new InfeasibleProblemException(
                "Problem is infeasible with the declared arcs: flow was forced onto non-existent route(s) "
                + String.join(", ", offenders) + ". Add arcs or adjust supply/demand.");
        }
    }
}
