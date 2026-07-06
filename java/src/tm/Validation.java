package tm;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Input validation mirroring python/solver/validation.py rule-for-rule. */
public final class Validation {
    public static final String DUMMY_SUPPLY_ID = "DUMMY_SUPPLY";
    public static final String DUMMY_DEMAND_ID = "DUMMY_DEMAND";

    private Validation() { }

    public record Balanced(List<SupplyNode> supply, List<DemandNode> demand, List<ArcCost> arcs) { }

    public static Balanced validateTransportation(List<SupplyNode> supply, List<DemandNode> demand,
                                                  List<ArcCost> arcs, boolean autoBalance) {
        requireNonEmpty(supply.size(), "supply");
        requireNonEmpty(demand.size(), "demand");
        requireNonEmpty(arcs.size(), "arcs");

        Set<String> supplyIds = uniqueIds(supply.stream().map(SupplyNode::getNodeId).toList(), "supply");
        Set<String> demandIds = uniqueIds(demand.stream().map(DemandNode::getNodeId).toList(), "demand");
        for (SupplyNode node : supply) requireNonNegative(node.getAmount(), "supply", node.getNodeId());
        for (DemandNode node : demand) requireNonNegative(node.getAmount(), "demand", node.getNodeId());

        Set<String> overlap = new HashSet<>(supplyIds);
        overlap.retainAll(demandIds);
        if (!overlap.isEmpty()) {
            throw new ProblemValidationException("Node id(s) " + overlap
                + " appear as both supply and demand. Use distinct ids (or model it as transshipment).");
        }

        Set<String> seenArcs = new HashSet<>();
        for (ArcCost arc : arcs) {
            String label = arc.getFromNode() + "->" + arc.getToNode();
            if (!supplyIds.contains(arc.getFromNode())) {
                throw new ProblemValidationException("Arc " + label + ": '" + arc.getFromNode()
                    + "' is not a declared supply node.");
            }
            if (!demandIds.contains(arc.getToNode())) {
                throw new ProblemValidationException("Arc " + label + ": '" + arc.getToNode()
                    + "' is not a declared demand node.");
            }
            if (arc.getCost() < 0) {
                throw new ProblemValidationException("Arc " + label + " has negative cost "
                    + arc.getCost() + ". Costs must be >= 0.");
            }
            if (!seenArcs.add(label)) {
                throw new ProblemValidationException("Arc " + label + " is declared more than once.");
            }
        }

        int totalSupply = supply.stream().mapToInt(SupplyNode::getAmount).sum();
        int totalDemand = demand.stream().mapToInt(DemandNode::getAmount).sum();
        if (totalSupply != totalDemand) {
            if (!autoBalance) {
                throw new ProblemValidationException("Problem is unbalanced: total supply " + totalSupply
                    + " != total demand " + totalDemand
                    + ". Re-run with --auto-balance to add a zero-cost dummy node, or fix the input CSVs.");
            }
            return balanceWithDummy(supply, demand, arcs, totalSupply, totalDemand);
        }
        return new Balanced(supply, demand, arcs);
    }

    public static Set<String> validateTransshipment(List<SupplyNode> supply, List<DemandNode> demand,
                                                    List<ArcCost> arcs) {
        requireNonEmpty(supply.size(), "supply");
        requireNonEmpty(demand.size(), "demand");
        requireNonEmpty(arcs.size(), "arcs");
        Set<String> supplyIds = uniqueIds(supply.stream().map(SupplyNode::getNodeId).toList(), "supply");
        Set<String> demandIds = uniqueIds(demand.stream().map(DemandNode::getNodeId).toList(), "demand");

        Set<String> arcNodes = new HashSet<>();
        for (ArcCost arc : arcs) {
            arcNodes.add(arc.getFromNode());
            arcNodes.add(arc.getToNode());
            String label = arc.getFromNode() + "->" + arc.getToNode();
            if (arc.getCost() < 0) {
                throw new ProblemValidationException("Arc " + label + " has negative cost " + arc.getCost() + ".");
            }
            if (supplyIds.contains(arc.getToNode()) && !demandIds.contains(arc.getToNode())) {
                throw new ProblemValidationException("Arc " + label + " flows INTO pure supply node '"
                    + arc.getToNode() + "'.");
            }
            if (demandIds.contains(arc.getFromNode()) && !supplyIds.contains(arc.getFromNode())) {
                throw new ProblemValidationException("Arc " + label + " flows OUT of pure demand node '"
                    + arc.getFromNode() + "'.");
            }
        }

        int totalSupply = supply.stream().mapToInt(SupplyNode::getAmount).sum();
        int totalDemand = demand.stream().mapToInt(DemandNode::getAmount).sum();
        if (totalSupply < totalDemand) {
            throw new ProblemValidationException("Infeasible: total supply " + totalSupply
                + " < total demand " + totalDemand + ".");
        }
        Set<String> intermediates = new HashSet<>(arcNodes);
        intermediates.removeAll(supplyIds);
        intermediates.removeAll(demandIds);
        return intermediates;
    }

    private static Balanced balanceWithDummy(List<SupplyNode> supply, List<DemandNode> demand,
                                             List<ArcCost> arcs, int totalSupply, int totalDemand) {
        List<SupplyNode> newSupply = new ArrayList<>(supply);
        List<DemandNode> newDemand = new ArrayList<>(demand);
        List<ArcCost> newArcs = new ArrayList<>(arcs);
        if (totalSupply > totalDemand) {
            newDemand.add(new DemandNode(DUMMY_DEMAND_ID, totalSupply - totalDemand));
            for (SupplyNode node : supply) newArcs.add(new ArcCost(node.getNodeId(), DUMMY_DEMAND_ID, 0));
        } else {
            newSupply.add(new SupplyNode(DUMMY_SUPPLY_ID, totalDemand - totalSupply));
            for (DemandNode node : demand) newArcs.add(new ArcCost(DUMMY_SUPPLY_ID, node.getNodeId(), 0));
        }
        return new Balanced(newSupply, newDemand, newArcs);
    }

    private static void requireNonEmpty(int size, String label) {
        if (size == 0) throw new ProblemValidationException("No " + label + " rows were provided. Check the CSV.");
    }

    private static Set<String> uniqueIds(List<String> ids, String label) {
        Set<String> seen = new HashSet<>();
        for (String id : ids) {
            if (id == null || id.isBlank()) {
                throw new ProblemValidationException("A " + label + " row has an empty node id.");
            }
            if (!seen.add(id)) {
                throw new ProblemValidationException("Duplicate " + label + " node id '" + id + "'.");
            }
        }
        return seen;
    }

    private static void requireNonNegative(int amount, String label, String nodeId) {
        if (amount < 0) {
            throw new ProblemValidationException(label + " node '" + nodeId + "' has negative amount "
                + amount + ". Amounts must be >= 0.");
        }
    }
}
