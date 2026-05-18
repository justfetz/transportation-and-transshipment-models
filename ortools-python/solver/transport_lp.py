from ortools.linear_solver import pywraplp

from .models import ArcCost, DemandNode, SupplyNode


def solve_transportation_lp(supply: list[SupplyNode], demand: list[DemandNode], arcs: list[ArcCost]) -> list[dict]:
    solver = pywraplp.Solver.CreateSolver("GLOP")
    if solver is None:
        raise RuntimeError("Failed to create OR-Tools linear solver.")

    flow = {}
    for arc in arcs:
        flow[(arc.from_node, arc.to_node)] = solver.NumVar(0, solver.infinity(), f"flow_{arc.from_node}_{arc.to_node}")

    for node in supply:
        solver.Add(sum(flow[(arc.from_node, arc.to_node)] for arc in arcs if arc.from_node == node.node_id) == node.amount)
    for node in demand:
        solver.Add(sum(flow[(arc.from_node, arc.to_node)] for arc in arcs if arc.to_node == node.node_id) == node.amount)

    solver.Minimize(sum(arc.cost * flow[(arc.from_node, arc.to_node)] for arc in arcs))
    status = solver.Solve()
    if status != pywraplp.Solver.OPTIMAL:
        raise RuntimeError("Transportation LP did not solve to optimality.")

    allocations = []
    for arc in arcs:
        quantity = int(round(flow[(arc.from_node, arc.to_node)].solution_value()))
        if quantity > 0:
            allocations.append({"from_node": arc.from_node, "to_node": arc.to_node, "quantity": quantity, "unit_cost": arc.cost})
    return allocations
