from ortools.linear_solver import pywraplp

from .models import ArcCost, DemandNode, SupplyNode


def solve_transshipment_lp(supply: list[SupplyNode], demand: list[DemandNode], arcs: list[ArcCost]) -> list[dict]:
    solver = pywraplp.Solver.CreateSolver("GLOP")
    if solver is None:
        raise RuntimeError("Failed to create OR-Tools linear solver.")

    flow = {}
    for arc in arcs:
        flow[(arc.from_node, arc.to_node)] = solver.NumVar(0, solver.infinity(), f"flow_{arc.from_node}_{arc.to_node}")

    sources = {node.node_id for node in supply}
    destinations = {node.node_id for node in demand}
    all_nodes = {arc.from_node for arc in arcs} | {arc.to_node for arc in arcs}
    supply_map = {node.node_id: node.amount for node in supply}
    demand_map = {node.node_id: node.amount for node in demand}

    for node in all_nodes:
        outbound = sum(flow[(arc.from_node, arc.to_node)] for arc in arcs if arc.from_node == node)
        inbound = sum(flow[(arc.from_node, arc.to_node)] for arc in arcs if arc.to_node == node)
        if node in sources:
            solver.Add(outbound - inbound == supply_map[node])
        elif node in destinations:
            solver.Add(inbound - outbound == demand_map[node])
        else:
            solver.Add(inbound == outbound)

    solver.Minimize(sum(arc.cost * flow[(arc.from_node, arc.to_node)] for arc in arcs))
    status = solver.Solve()
    if status != pywraplp.Solver.OPTIMAL:
        raise RuntimeError("Transshipment LP did not solve to optimality.")

    sources = {node.node_id for node in supply}
    destinations = {node.node_id for node in demand}

    first_leg_flow = {}
    second_leg_flow = {}
    arc_cost_map = {(arc.from_node, arc.to_node): arc.cost for arc in arcs}

    for arc in arcs:
        quantity = int(round(flow[(arc.from_node, arc.to_node)].solution_value()))
        if quantity <= 0:
            continue
        if arc.from_node in sources:
            first_leg_flow[(arc.from_node, arc.to_node)] = quantity
        elif arc.to_node in destinations:
            second_leg_flow[(arc.from_node, arc.to_node)] = quantity

    route_allocations = []
    for (source, hub), inbound_quantity in list(first_leg_flow.items()):
        remaining_inbound = inbound_quantity
        candidate_second_legs = sorted(
            [pair for pair in second_leg_flow if pair[0] == hub],
            key=lambda pair: (arc_cost_map[pair], pair[1]),
        )
        for second_leg in candidate_second_legs:
            destination = second_leg[1]
            remaining_outbound = second_leg_flow[second_leg]
            shipped = min(remaining_inbound, remaining_outbound)
            if shipped > 0:
                route_allocations.append({
                    "from_node": source,
                    "via_node": hub,
                    "to_node": destination,
                    "quantity": shipped,
                    "unit_cost": arc_cost_map[(source, hub)] + arc_cost_map[(hub, destination)],
                })
                remaining_inbound -= shipped
                second_leg_flow[second_leg] -= shipped
            if remaining_inbound == 0:
                break

    return route_allocations
