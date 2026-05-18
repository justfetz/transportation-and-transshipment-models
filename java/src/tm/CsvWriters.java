package tm;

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
                allocation.getFromNode(),
                allocation.getViaNode() == null ? "" : allocation.getViaNode(),
                allocation.getToNode(),
                allocation.getQuantity(),
                allocation.getUnitCost()));
        }
        Files.write(path, lines);
    }
}
