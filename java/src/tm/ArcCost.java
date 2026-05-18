package tm;

public class ArcCost {
    private final String fromNode;
    private final String toNode;
    private final int cost;

    public ArcCost(String fromNode, String toNode, int cost) {
        this.fromNode = fromNode;
        this.toNode = toNode;
        this.cost = cost;
    }

    public String getFromNode() { return fromNode; }
    public String getToNode() { return toNode; }
    public int getCost() { return cost; }
}
