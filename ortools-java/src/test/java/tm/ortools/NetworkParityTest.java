package tm.ortools;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NetworkParityTest {
    @Test
    void transportationSampleMovesAllFlow() throws Exception {
        CsvReaders readers = new CsvReaders();
        var allocations = new TransportationSolver().solve(
            readers.readSupply(Path.of("..", "input", "transport_supply.csv")),
            readers.readDemand(Path.of("..", "input", "transport_demand.csv")),
            readers.readArcCosts(Path.of("..", "input", "transport_costs.csv"))
        );
        assertEquals(125, allocations.stream().mapToInt(FlowAllocation::quantity).sum());
    }

    @Test
    void transshipmentSampleMovesAllDemand() throws Exception {
        CsvReaders readers = new CsvReaders();
        var allocations = new TransshipmentSolver().solve(
            readers.readSupply(Path.of("..", "input", "transshipment_supply.csv")),
            readers.readDemand(Path.of("..", "input", "transshipment_demand.csv")),
            readers.readArcCosts(Path.of("..", "input", "transshipment_arcs.csv"))
        );
        assertEquals(80, allocations.stream().mapToInt(FlowAllocation::quantity).sum());
    }
}
