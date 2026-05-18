package tm;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class CsvReaders {
    public List<SupplyNode> readSupply(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        List<SupplyNode> items = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            String[] tokens = lines.get(index).trim().split(",");
            if (tokens.length < 2 || tokens[0].isBlank()) continue;
            items.add(new SupplyNode(tokens[0].trim(), Integer.parseInt(tokens[1].trim())));
        }
        return items;
    }

    public List<DemandNode> readDemand(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        List<DemandNode> items = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            String[] tokens = lines.get(index).trim().split(",");
            if (tokens.length < 2 || tokens[0].isBlank()) continue;
            items.add(new DemandNode(tokens[0].trim(), Integer.parseInt(tokens[1].trim())));
        }
        return items;
    }

    public List<ArcCost> readArcCosts(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        List<ArcCost> items = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            String[] tokens = lines.get(index).trim().split(",");
            if (tokens.length < 3 || tokens[0].isBlank()) continue;
            items.add(new ArcCost(tokens[0].trim(), tokens[1].trim(), Integer.parseInt(tokens[2].trim())));
        }
        return items;
    }
}
