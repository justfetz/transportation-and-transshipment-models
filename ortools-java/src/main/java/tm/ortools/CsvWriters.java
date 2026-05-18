package tm.ortools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class CsvWriters {
    public void write(Path path, List<FlowAllocation> allocations) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("from_node,via_node,to_node,quantity,unit_cost");
        for (FlowAllocation allocation : allocations) {
            lines.add(String.format("%s,%s,%s,%d,%d",
                allocation.fromNode(), allocation.viaNode() == null ? "" : allocation.viaNode(), allocation.toNode(), allocation.quantity(), allocation.unitCost()));
        }
        Files.write(path, lines);
    }
}
