package tm;

public class SupplyNode {
    private final String nodeId;
    private final int amount;

    public SupplyNode(String nodeId, int amount) {
        this.nodeId = nodeId;
        this.amount = amount;
    }

    public String getNodeId() { return nodeId; }
    public int getAmount() { return amount; }
}
