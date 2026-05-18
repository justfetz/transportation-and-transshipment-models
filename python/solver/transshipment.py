from .models import ArcCost, DemandNode, SupplyNode


def solve_transshipment_greedy(supply: list[SupplyNode], demand: list[DemandNode], arcs: list[ArcCost]) -> list[dict]:
    remaining_supply = {node.node_id: node.amount for node in supply}
    remaining_demand = {node.node_id: node.amount for node in demand}
    sources = {node.node_id for node in supply}
    destinations = {node.node_id for node in demand}

    first_legs = [arc for arc in arcs if arc.from_node in sources]
    second_legs = [arc for arc in arcs if arc.to_node in destinations]

    routes = []
    for first in first_legs:
        for second in second_legs:
            if first.to_node == second.from_node:
                routes.append((first.from_node, first.to_node, second.to_node, first.cost + second.cost))

    allocations: list[dict] = []
    for source, hub, destination, route_cost in sorted(routes, key=lambda item: (item[3], item[0], item[2])):
        shipped = min(remaining_supply.get(source, 0), remaining_demand.get(destination, 0))
        if shipped > 0:
            allocations.append({
                "from_node": source,
                "via_node": hub,
                "to_node": destination,
                "quantity": shipped,
                "unit_cost": route_cost,
            })
            remaining_supply[source] -= shipped
            remaining_demand[destination] -= shipped
    return allocations
