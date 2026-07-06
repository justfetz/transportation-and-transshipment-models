package tm.tests;

import java.util.List;

import tm.ArcCost;
import tm.DemandNode;
import tm.FlowAllocation;
import tm.InfeasibleProblemException;
import tm.ModiSolver;
import tm.OptimalSolver;
import tm.ProblemValidationException;
import tm.SupplyNode;
import tm.Tableau;

/** Case-for-case mirror of python/tests/test_optimal_methods.py. */
public class TestOptimalMethods {
    private static final List<String> METHODS = List.of("northwest", "least-cost", "vam");

    public static void main(String[] args) {
        testHandVerifiedOptimumFromAllStarts();
        testSampleProblemAllStartsAgree();
        testCertificateOnSampleProblem();
        testDegenerateProblem();
        testInfeasibleMissingArc();
        testUnbalancedRejected();
        testAutoBalance();
        testTransshipmentSample();
        testTransshipmentDirectArc();
        System.out.println("Java optimal-method tests passed.");
    }

    private static List<SupplyNode> tinySupply() {
        return List.of(new SupplyNode("A", 10), new SupplyNode("B", 15));
    }

    private static List<DemandNode> tinyDemand() {
        return List.of(new DemandNode("X", 12), new DemandNode("Y", 13));
    }

    private static List<ArcCost> tinyArcs() {
        return List.of(new ArcCost("A", "X", 9), new ArcCost("A", "Y", 1),
            new ArcCost("B", "X", 1), new ArcCost("B", "Y", 9));
    }

    private static List<SupplyNode> sampleSupply() {
        return List.of(new SupplyNode("S1", 35), new SupplyNode("S2", 50), new SupplyNode("S3", 40));
    }

    private static List<DemandNode> sampleDemand() {
        return List.of(new DemandNode("D1", 30), new DemandNode("D2", 45),
            new DemandNode("D3", 25), new DemandNode("D4", 25));
    }

    private static List<ArcCost> sampleArcs() {
        return List.of(
            new ArcCost("S1", "D1", 8), new ArcCost("S1", "D2", 6), new ArcCost("S1", "D3", 10), new ArcCost("S1", "D4", 9),
            new ArcCost("S2", "D1", 9), new ArcCost("S2", "D2", 12), new ArcCost("S2", "D3", 13), new ArcCost("S2", "D4", 7),
            new ArcCost("S3", "D1", 14), new ArcCost("S3", "D2", 9), new ArcCost("S3", "D3", 16), new ArcCost("S3", "D4", 5));
    }

    private static void testHandVerifiedOptimumFromAllStarts() {
        for (String method : METHODS) {
            Tableau tableau = OptimalSolver.solveTransportationOptimal(
                tinySupply(), tinyDemand(), tinyArcs(), method, false);
            assertEquals(49, tableau.totalCost(), "tiny optimum from " + method);
        }
    }

    private static void testSampleProblemAllStartsAgree() {
        long expected = -1;
        for (String method : METHODS) {
            Tableau tableau = OptimalSolver.solveTransportationOptimal(
                sampleSupply(), sampleDemand(), sampleArcs(), method, false);
            if (expected == -1) expected = tableau.totalCost();
            assertEquals(expected, tableau.totalCost(), "sample optimum from " + method);
        }
        assertEquals(1020, expected, "sample optimum matches python track");
    }

    private static void testCertificateOnSampleProblem() {
        Tableau tableau = OptimalSolver.solveTransportationOptimal(
            sampleSupply(), sampleDemand(), sampleArcs(), "northwest", false);
        assertTrue(ModiSolver.certifyOptimal(tableau), "optimality certificate");
    }

    private static void testDegenerateProblem() {
        Tableau tableau = OptimalSolver.solveTransportationOptimal(
            List.of(new SupplyNode("A", 10), new SupplyNode("B", 10)),
            List.of(new DemandNode("X", 10), new DemandNode("Y", 10)),
            List.of(new ArcCost("A", "X", 1), new ArcCost("A", "Y", 8),
                new ArcCost("B", "X", 8), new ArcCost("B", "Y", 1)),
            "northwest", false);
        assertEquals(20, tableau.totalCost(), "degenerate optimum");
    }

    private static void testInfeasibleMissingArc() {
        try {
            OptimalSolver.solveTransportationOptimal(
                List.of(new SupplyNode("A", 5), new SupplyNode("B", 5)),
                List.of(new DemandNode("X", 5), new DemandNode("Y", 5)),
                List.of(new ArcCost("A", "X", 1), new ArcCost("B", "X", 1)),
                "vam", false);
            throw new AssertionError("expected InfeasibleProblemException");
        } catch (InfeasibleProblemException expected) {
            assertTrue(expected.getMessage().contains("Y"), "infeasible message names the node");
        }
    }

    private static void testUnbalancedRejected() {
        try {
            OptimalSolver.solveTransportationOptimal(
                List.of(new SupplyNode("A", 100)),
                List.of(new DemandNode("X", 60)),
                List.of(new ArcCost("A", "X", 2)),
                "vam", false);
            throw new AssertionError("expected ProblemValidationException");
        } catch (ProblemValidationException expected) {
            assertTrue(expected.getMessage().contains("unbalanced"), "unbalanced message");
        }
    }

    private static void testAutoBalance() {
        Tableau tableau = OptimalSolver.solveTransportationOptimal(
            List.of(new SupplyNode("A", 100)),
            List.of(new DemandNode("X", 60)),
            List.of(new ArcCost("A", "X", 2)),
            "vam", true);
        long realCost = 0;
        int realQty = 0;
        for (FlowAllocation row : tableau.toAllocations()) {
            if (!row.getToNode().contains("DUMMY")) {
                realCost += (long) row.getQuantity() * row.getUnitCost();
                realQty += row.getQuantity();
            }
        }
        assertEquals(60, realQty, "auto-balance real quantity");
        assertEquals(120, realCost, "auto-balance real cost");
    }

    private static void testTransshipmentSample() {
        List<FlowAllocation> flows = OptimalSolver.solveTransshipmentOptimal(
            List.of(new SupplyNode("P1", 45), new SupplyNode("P2", 35)),
            List.of(new DemandNode("M1", 20), new DemandNode("M2", 30), new DemandNode("M3", 30)),
            List.of(new ArcCost("P1", "H1", 3), new ArcCost("P1", "H2", 5),
                new ArcCost("P2", "H1", 4), new ArcCost("P2", "H2", 2),
                new ArcCost("H1", "M1", 4), new ArcCost("H1", "M2", 6), new ArcCost("H1", "M3", 5),
                new ArcCost("H2", "M1", 7), new ArcCost("H2", "M2", 3), new ArcCost("H2", "M3", 4)),
            "vam");
        assertEquals(520, OptimalSolver.totalCost(flows), "transshipment optimum matches python track");
        int delivered = flows.stream()
            .filter(flow -> flow.getToNode().startsWith("M"))
            .mapToInt(FlowAllocation::getQuantity).sum();
        assertEquals(80, delivered, "all demand delivered");
    }

    private static void testTransshipmentDirectArc() {
        List<FlowAllocation> flows = OptimalSolver.solveTransshipmentOptimal(
            List.of(new SupplyNode("P", 10)),
            List.of(new DemandNode("M", 10)),
            List.of(new ArcCost("P", "H", 5), new ArcCost("H", "M", 5), new ArcCost("P", "M", 3)),
            "vam");
        assertEquals(1, flows.size(), "direct arc flow count");
        assertEquals(30, OptimalSolver.totalCost(flows), "direct arc wins");
    }

    private static void assertEquals(long expected, long actual, String label) {
        if (expected != actual) {
            throw new AssertionError("Expected " + label + " to be " + expected + " but was " + actual);
        }
    }

    private static void assertTrue(boolean condition, String label) {
        if (!condition) throw new AssertionError("Expected " + label + " to be true");
    }
}
