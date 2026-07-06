package tm;

import java.nio.file.Path;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        if (args.length < 3) {
            System.out.println("Usage: java tm.Main <input-dir> <transport-output.csv> <transshipment-output.csv>"
                + " [--method northwest|least-cost|vam|greedy] [--no-improve] [--auto-balance] [--compare]");
            return;
        }
        try {
            run(args);
        } catch (ProblemValidationException e) {
            System.err.println("Input problem: " + e.getMessage());
            System.exit(2);
        } catch (InfeasibleProblemException e) {
            System.err.println("Infeasible: " + e.getMessage());
            System.exit(3);
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void run(String[] args) throws Exception {
        Path inputDir = Path.of(args[0]);
        String method = "vam";
        boolean noImprove = false;
        boolean autoBalance = false;
        boolean compare = false;
        for (int i = 3; i < args.length; i++) {
            switch (args[i]) {
                case "--method" -> method = args[++i];
                case "--no-improve" -> noImprove = true;
                case "--auto-balance" -> autoBalance = true;
                case "--compare" -> compare = true;
                default -> throw new IllegalArgumentException("Unknown flag: " + args[i]);
            }
        }

        CsvReaders readers = new CsvReaders();
        CsvWriters writers = new CsvWriters();
        List<SupplyNode> supply = readers.readSupply(inputDir.resolve("transport_supply.csv"));
        List<DemandNode> demand = readers.readDemand(inputDir.resolve("transport_demand.csv"));
        List<ArcCost> costs = readers.readArcCosts(inputDir.resolve("transport_costs.csv"));

        List<FlowAllocation> transport;
        if (compare) {
            Tableau optimal = OptimalSolver.solveTransportationOptimal(supply, demand, costs, "vam", autoBalance);
            System.out.printf("%-14s%14s%16s%n", "method", "initial cost", "gap vs optimal");
            for (String name : List.of("northwest", "least-cost", "vam")) {
                Tableau t = OptimalSolver.solveTransportationInitialOnly(supply, demand, costs, name, autoBalance);
                System.out.printf("%-14s%14d%16d%n", name, t.totalCost(), t.totalCost() - optimal.totalCost());
            }
            System.out.printf("%-14s%14d%16d%n", "optimal", optimal.totalCost(), 0);
            transport = optimal.toAllocations();
        } else if (method.equals("greedy")) {
            transport = new TransportationSolver().solve(supply, demand, costs);
            System.out.println("greedy heuristic cost: " + OptimalSolver.totalCost(transport)
                + " (not guaranteed optimal)");
        } else if (noImprove) {
            Tableau t = OptimalSolver.solveTransportationInitialOnly(supply, demand, costs, method, autoBalance);
            transport = t.toAllocations();
            System.out.println(method + " initial cost: " + t.totalCost() + " (no MODI pass)");
        } else {
            Tableau t = OptimalSolver.solveTransportationOptimal(supply, demand, costs, method, autoBalance);
            transport = t.toAllocations();
            System.out.println("optimal cost: " + t.totalCost() + " (start: " + method + ", improved by MODI)");
        }

        List<FlowAllocation> transshipment;
        if (method.equals("greedy")) {
            transshipment = new TransshipmentSolver().solve(
                readers.readSupply(inputDir.resolve("transshipment_supply.csv")),
                readers.readDemand(inputDir.resolve("transshipment_demand.csv")),
                readers.readArcCosts(inputDir.resolve("transshipment_arcs.csv")));
        } else {
            transshipment = OptimalSolver.solveTransshipmentOptimal(
                readers.readSupply(inputDir.resolve("transshipment_supply.csv")),
                readers.readDemand(inputDir.resolve("transshipment_demand.csv")),
                readers.readArcCosts(inputDir.resolve("transshipment_arcs.csv")),
                "vam");
            System.out.println("transshipment optimal cost: " + OptimalSolver.totalCost(transshipment));
        }

        writers.write(Path.of(args[1]), transport);
        writers.write(Path.of(args[2]), transshipment);
        System.out.printf("Created %d transportation allocations and %d transshipment allocations.%n",
            transport.size(), transshipment.size());
    }
}
