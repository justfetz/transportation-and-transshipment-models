package tm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TransportationSolver {
    public List<FlowAllocation> solve(List<SupplyNode> supply, List<DemandNode> demand, List<ArcCost> costs) {
        Map<String, Integer> remainingSupply = new HashMap<>();
        Map<String, Integer> remainingDemand = new HashMap<>();
        for (SupplyNode node : supply) remainingSupply.put(node.getNodeId(), node.getAmount());
        for (DemandNode node : demand) remainingDemand.put(node.getNodeId(), node.getAmount());

        List<ArcCost> sortedCosts = new ArrayList<>(costs);
        sortedCosts.sort(Comparator.comparingInt(ArcCost::getCost));

        List<FlowAllocation> allocations = new ArrayList<>();
        for (ArcCost arc : sortedCosts) {
            int available = remainingSupply.getOrDefault(arc.getFromNode(), 0);
            int needed = remainingDemand.getOrDefault(arc.getToNode(), 0);
            int shipped = Math.min(available, needed);
            if (shipped > 0) {
                allocations.add(new FlowAllocation(arc.getFromNode(), null, arc.getToNode(), shipped, arc.getCost()));
                remainingSupply.put(arc.getFromNode(), available - shipped);
                remainingDemand.put(arc.getToNode(), needed - shipped);
            }
        }
        return allocations;
    }
}
