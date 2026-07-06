package tm;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

/** High-level exact solvers, incl. the transshipment -> transportation reduction.
 *  Mirrors python/solver/optimal.py. */
public final class OptimalSolver {
    public static final String SUFFIX_OUT = "__out";
    public static final String SUFFIX_IN = "__in";

    private OptimalSolver() { }

    public static UnaryOperator<Tableau> initialMethod(String name) {
        return switch (name) {
            case "northwest" -> InitialSolutions::northwestCorner;
            case "least-cost" -> InitialSolutions::leastCost;
            case "vam" -> InitialSolutions::vogel;
            default -> throw new IllegalArgumentException(
                "Unknown initial method '" + name + "'. Choose from: [least-cost, northwest, vam].");
        };
    }

    public static Tableau solveTransportationOptimal(List<SupplyNode> supply, List<DemandNode> demand,
                                                     List<ArcCost> arcs, String method, boolean autoBalance) {
        Validation.Balanced balanced = Validation.validateTransportation(supply, demand, arcs, autoBalance);
        Tableau tableau = initialMethod(method)
            .apply(new Tableau(balanced.supply(), balanced.demand(), balanced.arcs()));
        return ModiSolver.improve(tableau);
    }

    public static Tableau solveTransportationInitialOnly(List<SupplyNode> supply, List<DemandNode> demand,
                                                         List<ArcCost> arcs, String method, boolean autoBalance) {
        Validation.Balanced balanced = Validation.validateTransportation(supply, demand, arcs, autoBalance);
        return initialMethod(method).apply(new Tableau(balanced.supply(), balanced.demand(), balanced.arcs()));
    }

    public static List<FlowAllocation> solveTransshipmentOptimal(List<SupplyNode> supply, List<DemandNode> demand,
                                                                 List<ArcCost> arcs, String method) {
        Set<String> intermediates = new TreeSet<>(Validation.validateTransshipment(supply, demand, arcs));
        int buffer = supply.stream().mapToInt(SupplyNode::getAmount).sum();

        List<SupplyNode> expSupply = new ArrayList<>(supply);
        List<DemandNode> expDemand = new ArrayList<>(demand);
        for (String node : intermediates) {
            expSupply.add(new SupplyNode(node + SUFFIX_OUT, buffer));
            expDemand.add(new DemandNode(node + SUFFIX_IN, buffer));
        }

        List<ArcCost> expArcs = new ArrayList<>();
        for (ArcCost arc : arcs) {
            String from = intermediates.contains(arc.getFromNode()) ? arc.getFromNode() + SUFFIX_OUT : arc.getFromNode();
            String to = intermediates.contains(arc.getToNode()) ? arc.getToNode() + SUFFIX_IN : arc.getToNode();
            expArcs.add(new ArcCost(from, to, arc.getCost()));
        }
        for (String node : intermediates) {
            expArcs.add(new ArcCost(node + SUFFIX_OUT, node + SUFFIX_IN, 0));
        }

        Tableau tableau = solveTransportationOptimal(expSupply, expDemand, expArcs, method, true);

        List<FlowAllocation> flows = new ArrayList<>();
        for (FlowAllocation row : tableau.toAllocations()) {
            String from = stripSuffix(row.getFromNode(), SUFFIX_OUT);
            String to = stripSuffix(row.getToNode(), SUFFIX_IN);
            if (from.equals(to)) continue; // buffer self-arc
            if (row.getFromNode().contains("DUMMY") || row.getToNode().contains("DUMMY")) continue;
            flows.add(new FlowAllocation(from, null, to, row.getQuantity(), row.getUnitCost()));
        }
        return flows;
    }

    public static long totalCost(List<FlowAllocation> flows) {
        long total = 0;
        for (FlowAllocation flow : flows) total += (long) flow.getQuantity() * flow.getUnitCost();
        return total;
    }

    private static String stripSuffix(String value, String suffix) {
        return value.endsWith(suffix) ? value.substring(0, value.length() - suffix.length()) : value;
    }
}
