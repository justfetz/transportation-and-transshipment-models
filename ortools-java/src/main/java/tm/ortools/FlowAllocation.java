package tm.ortools;
public record FlowAllocation(String fromNode, String viaNode, String toNode, int quantity, int unitCost) {}
