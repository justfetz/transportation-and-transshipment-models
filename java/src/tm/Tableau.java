package tm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Rectangular transportation tableau plus a (possibly partial) allocation.
 *  Missing arcs carry a big-M cost so the tableau stays rectangular; the MODI
 *  solver rejects any final solution that puts flow on a big-M cell. */
public class Tableau {
    public static final long BIG_M = 1_000_000_000L;

    public record Cell(int row, int col) implements Comparable<Cell> {
        @Override public int compareTo(Cell other) {
            int byRow = Integer.compare(row, other.row);
            return byRow != 0 ? byRow : Integer.compare(col, other.col);
        }
    }

    private final List<String> rowIds;
    private final List<String> colIds;
    private final long[][] costs;
    private final int[] supply;
    private final int[] demand;
    private final Map<Cell, Integer> allocation = new HashMap<>();

    public Tableau(List<SupplyNode> supplyNodes, List<DemandNode> demandNodes, List<ArcCost> arcs) {
        rowIds = new ArrayList<>();
        colIds = new ArrayList<>();
        Map<String, Integer> rowIndex = new HashMap<>();
        Map<String, Integer> colIndex = new HashMap<>();
        for (SupplyNode node : supplyNodes) {
            rowIndex.put(node.getNodeId(), rowIds.size());
            rowIds.add(node.getNodeId());
        }
        for (DemandNode node : demandNodes) {
            colIndex.put(node.getNodeId(), colIds.size());
            colIds.add(node.getNodeId());
        }
        costs = new long[rowIds.size()][colIds.size()];
        for (long[] row : costs) java.util.Arrays.fill(row, BIG_M);
        for (ArcCost arc : arcs) {
            costs[rowIndex.get(arc.getFromNode())][colIndex.get(arc.getToNode())] = arc.getCost();
        }
        supply = supplyNodes.stream().mapToInt(SupplyNode::getAmount).toArray();
        demand = demandNodes.stream().mapToInt(DemandNode::getAmount).toArray();
    }

    public int rowCount() { return rowIds.size(); }
    public int colCount() { return colIds.size(); }
    public String rowId(int r) { return rowIds.get(r); }
    public String colId(int c) { return colIds.get(c); }
    public long cost(int r, int c) { return costs[r][c]; }
    public int supplyAt(int r) { return supply[r]; }
    public int demandAt(int c) { return demand[c]; }
    public Map<Cell, Integer> allocation() { return allocation; }

    public long totalCost() {
        long total = 0;
        for (Map.Entry<Cell, Integer> entry : allocation.entrySet()) {
            total += cost(entry.getKey().row(), entry.getKey().col()) * entry.getValue();
        }
        return total;
    }

    public List<FlowAllocation> toAllocations() {
        List<FlowAllocation> rows = new ArrayList<>();
        for (Map.Entry<Cell, Integer> entry : new TreeMap<>(allocation).entrySet()) {
            if (entry.getValue() > 0) {
                Cell cell = entry.getKey();
                rows.add(new FlowAllocation(rowId(cell.row()), null, colId(cell.col()),
                    entry.getValue(), (int) cost(cell.row(), cell.col())));
            }
        }
        return rows;
    }
}
