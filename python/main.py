from pathlib import Path
import csv
import sys

from solver.io_utils import read_supply, read_demand, read_arcs
from solver.transportation import solve_transportation_greedy
from solver.transshipment import solve_transshipment_greedy


def write_allocations(path: Path, allocations):
    with path.open("w", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle)
        writer.writerow(["from_node", "via_node", "to_node", "quantity", "unit_cost"])
        for row in allocations:
            writer.writerow([row["from_node"], row.get("via_node", ""), row["to_node"], row["quantity"], row["unit_cost"]])


if __name__ == "__main__":
    if len(sys.argv) < 4:
        raise SystemExit("Usage: python main.py <input-dir> <transport-output.csv> <transshipment-output.csv>")

    input_dir = Path(sys.argv[1])
    transport = solve_transportation_greedy(
        read_supply(input_dir / "transport_supply.csv"),
        read_demand(input_dir / "transport_demand.csv"),
        read_arcs(input_dir / "transport_costs.csv"),
    )
    transshipment = solve_transshipment_greedy(
        read_supply(input_dir / "transshipment_supply.csv"),
        read_demand(input_dir / "transshipment_demand.csv"),
        read_arcs(input_dir / "transshipment_arcs.csv"),
    )
    write_allocations(Path(sys.argv[2]), transport)
    write_allocations(Path(sys.argv[3]), transshipment)
