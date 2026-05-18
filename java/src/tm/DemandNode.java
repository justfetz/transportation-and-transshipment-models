package tm;

public class DemandNode {
    private final String nodeId;
    private final int amount;

    public DemandNode(String nodeId, int amount) {
        this.nodeId = nodeId;
        this.amount = amount;
    }

    public String getNodeId() { return nodeId; }
    public int getAmount() { return amount; }
}
