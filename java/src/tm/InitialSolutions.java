package tm;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import tm.Tableau.Cell;

/** Northwest Corner, Least Cost, and Vogel's Approximation initial solutions.
 *  Mirrors python/solver/initial_solutions.py. */
public final class InitialSolutions {
    private InitialSolutions() { }

    public static Tableau northwestCorner(Tableau tableau) {
        int[] supply = remainingSupply(tableau);
        int[] demand = remainingDemand(tableau);
        int r = 0;
        int c = 0;
        while (r < supply.length && c < demand.length) {
            int qty = Math.min(supply[r], demand[c]);
            tableau.allocation().put(new Cell(r, c), qty);
            supply[r] -= qty;
            demand[c] -= qty;
            if (supply[r] == 0 && r < supply.length - 1) {
                r++;
            } else if (demand[c] == 0 && c < demand.length - 1) {
                c++;
            } else if (supply[r] == 0 && demand[c] == 0) {
                break;
            } else if (supply[r] == 0) {
                r++;
            } else {
                c++;
            }
        }
        return tableau;
    }

    public static Tableau leastCost(Tableau tableau) {
        int[] supply = remainingSupply(tableau);
        int[] demand = remainingDemand(tableau);
        List<long[]> cells = new ArrayList<>();
        for (int r = 0; r < supply.length; r++) {
            for (int c = 0; c < demand.length; c++) {
                cells.add(new long[] { tableau.cost(r, c), r, c });
            }
        }
        cells.sort((a, b) -> {
            int byCost = Long.compare(a[0], b[0]);
            if (byCost != 0) return byCost;
            int byRow = Long.compare(a[1], b[1]);
            return byRow != 0 ? byRow : Long.compare(a[2], b[2]);
        });
        for (long[] cell : cells) {
            int r = (int) cell[1];
            int c = (int) cell[2];
            int qty = Math.min(supply[r], demand[c]);
            if (qty > 0) {
                tableau.allocation().put(new Cell(r, c), qty);
                supply[r] -= qty;
                demand[c] -= qty;
            }
        }
        return tableau;
    }

    public static Tableau vogel(Tableau tableau) {
        int[] supply = remainingSupply(tableau);
        int[] demand = remainingDemand(tableau);
        Set<Integer> activeRows = new HashSet<>();
        Set<Integer> activeCols = new HashSet<>();
        for (int r = 0; r < supply.length; r++) if (supply[r] > 0) activeRows.add(r);
        for (int c = 0; c < demand.length; c++) if (demand[c] > 0) activeCols.add(c);

        while (!activeRows.isEmpty() && !activeCols.isEmpty()) {
            long bestPenalty = -1;
            long bestCost = Long.MAX_VALUE;
            int bestRow = -1;
            int bestCol = -1;
            for (int r : activeRows) {
                long[] two = twoSmallestInRow(tableau, r, activeCols);
                long penalty = two[1] == Long.MAX_VALUE ? two[0] : two[1] - two[0];
                int c = cheapestColInRow(tableau, r, activeCols);
                if (better(penalty, tableau.cost(r, c), bestPenalty, bestCost)) {
                    bestPenalty = penalty; bestCost = tableau.cost(r, c); bestRow = r; bestCol = c;
                }
            }
            for (int c : activeCols) {
                long[] two = twoSmallestInCol(tableau, c, activeRows);
                long penalty = two[1] == Long.MAX_VALUE ? two[0] : two[1] - two[0];
                int r = cheapestRowInCol(tableau, c, activeRows);
                if (better(penalty, tableau.cost(r, c), bestPenalty, bestCost)) {
                    bestPenalty = penalty; bestCost = tableau.cost(r, c); bestRow = r; bestCol = c;
                }
            }
            int qty = Math.min(supply[bestRow], demand[bestCol]);
            tableau.allocation().merge(new Cell(bestRow, bestCol), qty, Integer::sum);
            supply[bestRow] -= qty;
            demand[bestCol] -= qty;
            if (supply[bestRow] == 0) activeRows.remove(bestRow);
            if (demand[bestCol] == 0) activeCols.remove(bestCol);
        }
        return tableau;
    }

    private static boolean better(long penalty, long cost, long bestPenalty, long bestCost) {
        if (penalty != bestPenalty) return penalty > bestPenalty;
        return cost < bestCost;
    }

    private static long[] twoSmallestInRow(Tableau t, int r, Set<Integer> activeCols) {
        long first = Long.MAX_VALUE;
        long second = Long.MAX_VALUE;
        for (int c : activeCols) {
            long cost = t.cost(r, c);
            if (cost < first) { second = first; first = cost; }
            else if (cost < second) { second = cost; }
        }
        return new long[] { first, second };
    }

    private static long[] twoSmallestInCol(Tableau t, int c, Set<Integer> activeRows) {
        long first = Long.MAX_VALUE;
        long second = Long.MAX_VALUE;
        for (int r : activeRows) {
            long cost = t.cost(r, c);
            if (cost < first) { second = first; first = cost; }
            else if (cost < second) { second = cost; }
        }
        return new long[] { first, second };
    }

    private static int cheapestColInRow(Tableau t, int r, Set<Integer> activeCols) {
        int best = -1;
        for (int c : activeCols) {
            if (best == -1 || t.cost(r, c) < t.cost(r, best)
                || (t.cost(r, c) == t.cost(r, best) && c < best)) best = c;
        }
        return best;
    }

    private static int cheapestRowInCol(Tableau t, int c, Set<Integer> activeRows) {
        int best = -1;
        for (int r : activeRows) {
            if (best == -1 || t.cost(r, c) < t.cost(best, c)
                || (t.cost(r, c) == t.cost(best, c) && r < best)) best = r;
        }
        return best;
    }

    private static int[] remainingSupply(Tableau t) {
        int[] supply = new int[t.rowCount()];
        for (int r = 0; r < supply.length; r++) supply[r] = t.supplyAt(r);
        return supply;
    }

    private static int[] remainingDemand(Tableau t) {
        int[] demand = new int[t.colCount()];
        for (int c = 0; c < demand.length; c++) demand[c] = t.demandAt(c);
        return demand;
    }
}
