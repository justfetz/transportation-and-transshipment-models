package tm;

public class FlowAllocation {
    private final String fromNode;
    private final String viaNode;
    private final String toNode;
    private final int quantity;
    private final int unitCost;

    public FlowAllocation(String fromNode, String viaNode, String toNode, int quantity, int unitCost) {
        this.fromNode = fromNode;
        this.viaNode = viaNode;
        this.toNode = toNode;
        this.quantity = quantity;
        this.unitCost = unitCost;
    }

    public String getFromNode() { return fromNode; }
    public String getViaNode() { return viaNode; }
    public String getToNode() { return toNode; }
    public int getQuantity() { return quantity; }
    public int getUnitCost() { return unitCost; }
}
