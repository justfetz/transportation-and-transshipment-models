package tm;

import java.nio.file.Path;
import java.util.List;

public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Usage: java tm.Main <input-dir> <transport-output.csv> <transshipment-output.csv>");
            return;
        }

        Path inputDir = Path.of(args[0]);
        CsvReaders readers = new CsvReaders();
        CsvWriters writers = new CsvWriters();

        List<FlowAllocation> transport = new TransportationSolver().solve(
            readers.readSupply(inputDir.resolve("transport_supply.csv")),
            readers.readDemand(inputDir.resolve("transport_demand.csv")),
            readers.readArcCosts(inputDir.resolve("transport_costs.csv"))
        );

        List<FlowAllocation> transshipment = new TransshipmentSolver().solve(
            readers.readSupply(inputDir.resolve("transshipment_supply.csv")),
            readers.readDemand(inputDir.resolve("transshipment_demand.csv")),
            readers.readArcCosts(inputDir.resolve("transshipment_arcs.csv"))
        );

        writers.write(Path.of(args[1]), transport);
        writers.write(Path.of(args[2]), transshipment);
        System.out.printf("Created %d transportation allocations and %d transshipment allocations.%n",
            transport.size(), transshipment.size());
    }
}
