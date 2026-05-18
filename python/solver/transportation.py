from .models import ArcCost, DemandNode, SupplyNode


def solve_transportation_greedy(supply: list[SupplyNode], demand: list[DemandNode], arcs: list[ArcCost]) -> list[dict]:
    remaining_supply = {node.node_id: node.amount for node in supply}
    remaining_demand = {node.node_id: node.amount for node in demand}
    allocations: list[dict] = []

    for arc in sorted(arcs, key=lambda item: (item.cost, item.from_node, item.to_node)):
        shipped = min(remaining_supply.get(arc.from_node, 0), remaining_demand.get(arc.to_node, 0))
        if shipped > 0:
            allocations.append({
                "from_node": arc.from_node,
                "to_node": arc.to_node,
                "quantity": shipped,
                "unit_cost": arc.cost,
            })
            remaining_supply[arc.from_node] -= shipped
            remaining_demand[arc.to_node] -= shipped
    return allocations
