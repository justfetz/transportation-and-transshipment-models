package tm.ortools;

import com.google.ortools.Loader;
import com.google.ortools.linearsolver.MPConstraint;
import com.google.ortools.linearsolver.MPObjective;
import com.google.ortools.linearsolver.MPSolver;
import com.google.ortools.linearsolver.MPVariable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TransshipmentSolver {
    public List<FlowAllocation> solve(List<SupplyNode> supply, List<DemandNode> demand, List<ArcCost> arcs) {
        Loader.loadNativeLibraries();
        MPSolver solver = MPSolver.createSolver("GLOP");
        if (solver == null) throw new IllegalStateException("Failed to create linear solver.");
        List<MPVariable> vars = new ArrayList<>();
        for (int i = 0; i < arcs.size(); i++) vars.add(solver.makeNumVar(0.0, Double.POSITIVE_INFINITY, "flow_" + i));

        Set<String> sources = new HashSet<>();
        Set<String> destinations = new HashSet<>();
        Map<String, Integer> supplyMap = new HashMap<>();
        Map<String, Integer> demandMap = new HashMap<>();
        for (SupplyNode node : supply) { sources.add(node.nodeId()); supplyMap.put(node.nodeId(), node.amount()); }
        for (DemandNode node : demand) { destinations.add(node.nodeId()); demandMap.put(node.nodeId(), node.amount()); }
        Set<String> allNodes = new HashSet<>();
        for (ArcCost arc : arcs) { allNodes.add(arc.fromNode()); allNodes.add(arc.toNode()); }

        for (String node : allNodes) {
            double lb;
            double ub;
            if (sources.contains(node)) { lb = supplyMap.get(node); ub = supplyMap.get(node); }
            else if (destinations.contains(node)) { lb = -demandMap.get(node); ub = -demandMap.get(node); }
            else { lb = 0.0; ub = 0.0; }
            MPConstraint c = solver.makeConstraint(lb, ub);
            for (int i = 0; i < arcs.size(); i++) {
                if (arcs.get(i).fromNode().equals(node)) c.setCoefficient(vars.get(i), 1.0);
                if (arcs.get(i).toNode().equals(node)) c.setCoefficient(vars.get(i), -1.0);
            }
        }

        MPObjective objective = solver.objective();
        for (int i = 0; i < arcs.size(); i++) objective.setCoefficient(vars.get(i), arcs.get(i).cost());
        objective.setMinimization();
        if (solver.solve() != MPSolver.ResultStatus.OPTIMAL) throw new IllegalStateException("Transshipment LP did not solve.");

        Map<String, Integer> arcCostMap = new HashMap<>();
        Map<String, Integer> firstLegFlow = new HashMap<>();
        Map<String, Integer> secondLegFlow = new HashMap<>();
        for (int i = 0; i < arcs.size(); i++) {
            ArcCost arc = arcs.get(i);
            int quantity = (int)Math.round(vars.get(i).solutionValue());
            arcCostMap.put(arc.fromNode() + "->" + arc.toNode(), arc.cost());
            if (quantity <= 0) continue;
            if (sources.contains(arc.fromNode())) firstLegFlow.put(arc.fromNode() + "->" + arc.toNode(), quantity);
            else if (destinations.contains(arc.toNode())) secondLegFlow.put(arc.fromNode() + "->" + arc.toNode(), quantity);
        }

        List<FlowAllocation> result = new ArrayList<>();
        for (Map.Entry<String, Integer> firstLeg : new ArrayList<>(firstLegFlow.entrySet())) {
            String[] firstParts = firstLeg.getKey().split("->");
            String source = firstParts[0];
            String hub = firstParts[1];
            int remainingInbound = firstLeg.getValue();
            List<Map.Entry<String, Integer>> candidates = secondLegFlow.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(hub + "->") && entry.getValue() > 0)
                .sorted(Comparator.comparingInt(entry -> arcCostMap.get(entry.getKey())))
                .toList();
            for (Map.Entry<String, Integer> secondLeg : candidates) {
                String destination = secondLeg.getKey().split("->")[1];
                int shipped = Math.min(remainingInbound, secondLegFlow.get(secondLeg.getKey()));
                if (shipped > 0) {
                    result.add(new FlowAllocation(source, hub, destination, shipped,
                        arcCostMap.get(firstLeg.getKey()) + arcCostMap.get(secondLeg.getKey())));
                    remainingInbound -= shipped;
                    secondLegFlow.put(secondLeg.getKey(), secondLegFlow.get(secondLeg.getKey()) - shipped);
                }
                if (remainingInbound == 0) break;
            }
        }
        return result;
    }
}
