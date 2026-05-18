package tm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class TransshipmentSolver {
    public List<FlowAllocation> solve(List<SupplyNode> supply, List<DemandNode> demand, List<ArcCost> arcs) {
        Map<String, Integer> remainingSupply = new HashMap<>();
        Map<String, Integer> remainingDemand = new HashMap<>();
        for (SupplyNode node : supply) remainingSupply.put(node.getNodeId(), node.getAmount());
        for (DemandNode node : demand) remainingDemand.put(node.getNodeId(), node.getAmount());

        Set<String> sources = supply.stream().map(SupplyNode::getNodeId).collect(Collectors.toSet());
        Set<String> destinations = demand.stream().map(DemandNode::getNodeId).collect(Collectors.toSet());

        List<ArcCost> sourceToHub = arcs.stream().filter(arc -> sources.contains(arc.getFromNode())).toList();
        List<ArcCost> hubToDest = arcs.stream().filter(arc -> destinations.contains(arc.getToNode())).toList();

        List<RouteCandidate> routes = new ArrayList<>();
        for (ArcCost firstLeg : sourceToHub) {
            for (ArcCost secondLeg : hubToDest) {
                if (firstLeg.getToNode().equals(secondLeg.getFromNode())) {
                    routes.add(new RouteCandidate(
                        firstLeg.getFromNode(),
                        firstLeg.getToNode(),
                        secondLeg.getToNode(),
                        firstLeg.getCost() + secondLeg.getCost()
                    ));
                }
            }
        }
        routes.sort(Comparator.comparingInt(RouteCandidate::cost));

        List<FlowAllocation> allocations = new ArrayList<>();
        for (RouteCandidate route : routes) {
            int available = remainingSupply.getOrDefault(route.source(), 0);
            int needed = remainingDemand.getOrDefault(route.destination(), 0);
            int shipped = Math.min(available, needed);
            if (shipped > 0) {
                allocations.add(new FlowAllocation(route.source(), route.hub(), route.destination(), shipped, route.cost()));
                remainingSupply.put(route.source(), available - shipped);
                remainingDemand.put(route.destination(), needed - shipped);
            }
        }
        return allocations;
    }

    private record RouteCandidate(String source, String hub, String destination, int cost) {}
}
