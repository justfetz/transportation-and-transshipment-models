package tm.tests;

import tm.ArcCost;
import tm.DemandNode;
import tm.FlowAllocation;
import tm.SupplyNode;
import tm.TransshipmentSolver;
import tm.TransportationSolver;

import java.util.List;

public class TestModels {
    public static void main(String[] args) {
        testTransportation();
        testTransshipment();
        System.out.println("Java tests passed.");
    }

    private static void testTransportation() {
        List<FlowAllocation> allocations = new TransportationSolver().solve(
            List.of(new SupplyNode("S1", 10), new SupplyNode("S2", 5)),
            List.of(new DemandNode("D1", 8), new DemandNode("D2", 7)),
            List.of(
                new ArcCost("S1", "D1", 1),
                new ArcCost("S1", "D2", 5),
                new ArcCost("S2", "D1", 4),
                new ArcCost("S2", "D2", 2)
            )
        );
        int totalFlow = allocations.stream().mapToInt(FlowAllocation::getQuantity).sum();
        assertEquals(15, totalFlow, "transport total flow");
    }

    private static void testTransshipment() {
        List<FlowAllocation> allocations = new TransshipmentSolver().solve(
            List.of(new SupplyNode("P1", 10), new SupplyNode("P2", 8)),
            List.of(new DemandNode("M1", 8), new DemandNode("M2", 10)),
            List.of(
                new ArcCost("P1", "H1", 3),
                new ArcCost("P2", "H1", 2),
                new ArcCost("H1", "M1", 4),
                new ArcCost("H1", "M2", 5)
            )
        );
        int totalFlow = allocations.stream().mapToInt(FlowAllocation::getQuantity).sum();
        assertEquals(18, totalFlow, "transshipment total flow");
    }

    private static void assertEquals(int expected, int actual, String label) {
        if (expected != actual) {
            throw new AssertionError("Expected " + label + " to be " + expected + " but was " + actual);
        }
    }
}
