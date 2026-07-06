"""CSV readers/writers with human-friendly error reporting.

Accepted headers (case-insensitive):
- supply:  origin|source|node_id, supply|amount
- demand:  destination|node_id, demand|amount
- arcs:    from_node|origin, to_node|destination, cost
"""

from pathlib import Path
import csv

from .models import ArcCost, DemandNode, SupplyNode
from .validation import ProblemValidationError

_SUPPLY_ID = ("origin", "source", "node_id")
_SUPPLY_AMT = ("supply", "amount")
_DEMAND_ID = ("destination", "node_id")
_DEMAND_AMT = ("demand", "amount")
_ARC_FROM = ("from_node", "origin")
_ARC_TO = ("to_node", "destination")


def read_supply(path: Path) -> list[SupplyNode]:
    rows = _read_rows(path)
    id_col = _pick_column(rows, _SUPPLY_ID, path, "supply node id")
    amt_col = _pick_column(rows, _SUPPLY_AMT, path, "supply amount")
    return [
        SupplyNode(row[id_col].strip(), _to_int(row[amt_col], path, line))
        for line, row in enumerate(rows, start=2)
    ]


def read_demand(path: Path) -> list[DemandNode]:
    rows = _read_rows(path)
    id_col = _pick_column(rows, _DEMAND_ID, path, "demand node id")
    amt_col = _pick_column(rows, _DEMAND_AMT, path, "demand amount")
    return [
        DemandNode(row[id_col].strip(), _to_int(row[amt_col], path, line))
        for line, row in enumerate(rows, start=2)
    ]


def read_arcs(path: Path) -> list[ArcCost]:
    rows = _read_rows(path)
    from_col = _pick_column(rows, _ARC_FROM, path, "arc origin")
    to_col = _pick_column(rows, _ARC_TO, path, "arc destination")
    cost_col = _pick_column(rows, ("cost",), path, "arc cost")
    return [
        ArcCost(
            row[from_col].strip(),
            row[to_col].strip(),
            _to_int(row[cost_col], path, line),
        )
        for line, row in enumerate(rows, start=2)
    ]


def write_allocations(path: Path, allocations: list[dict]) -> None:
    with path.open("w", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle)
        writer.writerow(["from_node", "via_node", "to_node", "quantity", "unit_cost"])
        for row in allocations:
            writer.writerow(
                [
                    row["from_node"],
                    row.get("via_node", ""),
                    row["to_node"],
                    row["quantity"],
                    row["unit_cost"],
                ]
            )


def _read_rows(path: Path) -> list[dict]:
    if not path.exists():
        raise ProblemValidationError(f"Input file not found: {path}")
    with path.open("r", newline="", encoding="utf-8-sig") as handle:
        reader = csv.DictReader(handle)
        if not reader.fieldnames:
            raise ProblemValidationError(f"{path.name}: file is empty (no header row).")
        rows = [
            { (k or "").strip().lower(): (v or "") for k, v in row.items() }
            for row in reader
        ]
    if not rows:
        raise ProblemValidationError(f"{path.name}: header present but no data rows.")
    return rows


def _pick_column(rows: list[dict], names: tuple[str, ...], path: Path, what: str) -> str:
    for name in names:
        if name in rows[0]:
            return name
    raise ProblemValidationError(
        f"{path.name}: could not find a {what} column. "
        f"Expected one of {list(names)}, found {sorted(rows[0])}."
    )


def _to_int(value: str, path: Path, line: int) -> int:
    try:
        return int(str(value).strip())
    except (TypeError, ValueError):
        raise ProblemValidationError(
            f"{path.name} line {line}: '{value}' is not a whole number."
        ) from None
