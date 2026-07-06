"""Terminal front end for the transportation / transshipment solvers.

Examples
--------
Solve to optimality with a VAM start and print the plan:

    python main.py transportation --input-dir ../input --method vam

Compare all initial heuristics against the optimal cost:

    python main.py transportation --input-dir ../input --compare

Solve a transshipment network and write the flows to CSV:

    python main.py transshipment --input-dir ../input --output flows.csv
"""

import argparse
import sys
from pathlib import Path

from solver.initial_solutions import INITIAL_METHODS
from solver.io_utils import read_arcs, read_demand, read_supply, write_allocations
from solver.modi import InfeasibleProblemError
from solver.optimal import (
    solve_transportation_initial_only,
    solve_transportation_optimal,
    solve_transshipment_optimal,
    total_flow_cost,
)
from solver.transportation import solve_transportation_greedy
from solver.transshipment import solve_transshipment_greedy
from solver.validation import ProblemValidationError


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="transport-solver",
        description="Solve transportation and transshipment problems from CSV inputs.",
    )
    sub = parser.add_subparsers(dest="problem", required=True)

    tp = sub.add_parser("transportation", help="single-stage supply -> demand")
    tp.add_argument("--input-dir", type=Path, required=True,
                    help="directory containing transport_supply.csv, transport_demand.csv, transport_costs.csv")
    tp.add_argument("--method", choices=[*INITIAL_METHODS, "greedy"], default="vam",
                    help="initial solution method (default: vam)")
    tp.add_argument("--no-improve", action="store_true",
                    help="skip the MODI optimality pass; report the raw heuristic answer")
    tp.add_argument("--auto-balance", action="store_true",
                    help="add a zero-cost dummy node if supply != demand")
    tp.add_argument("--compare", action="store_true",
                    help="run every method and print a cost comparison table")
    tp.add_argument("--output", type=Path, help="write the plan to this CSV")

    ts = sub.add_parser("transshipment", help="supply -> hubs -> demand network")
    ts.add_argument("--input-dir", type=Path, required=True,
                    help="directory containing transshipment_supply.csv, transshipment_demand.csv, transshipment_arcs.csv")
    ts.add_argument("--method", choices=["optimal", "greedy"], default="optimal")
    ts.add_argument("--output", type=Path, help="write the flows to this CSV")
    return parser


def run_transportation(args) -> int:
    supply = read_supply(args.input_dir / "transport_supply.csv")
    demand = read_demand(args.input_dir / "transport_demand.csv")
    arcs = read_arcs(args.input_dir / "transport_costs.csv")

    if args.compare:
        optimal = solve_transportation_optimal(
            supply, demand, arcs, auto_balance=args.auto_balance
        )
        print(f"{'method':<14}{'initial cost':>14}{'gap vs optimal':>16}")
        for name in INITIAL_METHODS:
            t = solve_transportation_initial_only(
                supply, demand, arcs, name, auto_balance=args.auto_balance
            )
            gap = t.total_cost() - optimal.total_cost()
            print(f"{name:<14}{t.total_cost():>14}{gap:>16}")
        print(f"{'optimal':<14}{optimal.total_cost():>14}{0:>16}")
        rows = optimal.to_allocations()
    elif args.method == "greedy":
        rows = solve_transportation_greedy(supply, demand, arcs)
        print(f"greedy heuristic cost: {total_flow_cost(rows)} (not guaranteed optimal)")
    elif args.no_improve:
        t = solve_transportation_initial_only(
            supply, demand, arcs, args.method, auto_balance=args.auto_balance
        )
        rows = t.to_allocations()
        print(f"{args.method} initial cost: {t.total_cost()} (no MODI pass)")
    else:
        t = solve_transportation_optimal(
            supply, demand, arcs,
            initial_method=args.method, auto_balance=args.auto_balance,
        )
        rows = t.to_allocations()
        print(f"optimal cost: {t.total_cost()} (start: {args.method}, improved by MODI)")

    _emit(rows, args.output)
    return 0


def run_transshipment(args) -> int:
    supply = read_supply(args.input_dir / "transshipment_supply.csv")
    demand = read_demand(args.input_dir / "transshipment_demand.csv")
    arcs = read_arcs(args.input_dir / "transshipment_arcs.csv")

    if args.method == "greedy":
        rows = solve_transshipment_greedy(supply, demand, arcs)
        print(f"greedy heuristic cost: {total_flow_cost(rows)} (not guaranteed optimal)")
    else:
        rows = solve_transshipment_optimal(supply, demand, arcs)
        print(f"optimal cost: {total_flow_cost(rows)}")

    _emit(rows, args.output)
    return 0


def _emit(rows: list[dict], output: Path | None) -> None:
    for row in rows:
        via = f" via {row['via_node']}" if row.get("via_node") else ""
        print(f"  {row['from_node']}{via} -> {row['to_node']}: "
              f"{row['quantity']} units @ {row['unit_cost']}")
    if output:
        write_allocations(output, rows)
        print(f"wrote {output}")


def main(argv: list[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    try:
        if args.problem == "transportation":
            return run_transportation(args)
        return run_transshipment(args)
    except ProblemValidationError as exc:
        print(f"Input problem: {exc}", file=sys.stderr)
        return 2
    except InfeasibleProblemError as exc:
        print(f"Infeasible: {exc}", file=sys.stderr)
        return 3


if __name__ == "__main__":
    raise SystemExit(main())
