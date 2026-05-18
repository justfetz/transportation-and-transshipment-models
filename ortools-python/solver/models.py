from dataclasses import dataclass


@dataclass(frozen=True)
class SupplyNode:
    node_id: str
    amount: int


@dataclass(frozen=True)
class DemandNode:
    node_id: str
    amount: int


@dataclass(frozen=True)
class ArcCost:
    from_node: str
    to_node: str
    cost: int
