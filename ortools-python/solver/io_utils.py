from pathlib import Path
import csv

from .models import ArcCost, DemandNode, SupplyNode


def read_supply(path: Path) -> list[SupplyNode]:
    with path.open("r", newline="", encoding="utf-8") as handle:
        reader = csv.DictReader(handle)
        first = reader.fieldnames[0]
        return [SupplyNode(row[first], int(row[reader.fieldnames[1]])) for row in reader]


def read_demand(path: Path) -> list[DemandNode]:
    with path.open("r", newline="", encoding="utf-8") as handle:
        reader = csv.DictReader(handle)
        first = reader.fieldnames[0]
        return [DemandNode(row[first], int(row[reader.fieldnames[1]])) for row in reader]


def read_arcs(path: Path) -> list[ArcCost]:
    with path.open("r", newline="", encoding="utf-8") as handle:
        reader = csv.DictReader(handle)
        return [ArcCost(row["from_node"] if "from_node" in row else row["origin"], row["to_node"] if "to_node" in row else row["destination"], int(row["cost"])) for row in reader]
