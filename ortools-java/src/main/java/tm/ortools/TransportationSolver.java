package tm.ortools;

import com.google.ortools.Loader;
import com.google.ortools.linearsolver.MPConstraint;
import com.google.ortools.linearsolver.MPObjective;
import com.google.ortools.linearsolver.MPSolver;
import com.google.ortools.linearsolver.MPVariable;

import java.util.ArrayList;
import java.util.List;

public class TransportationSolver {
    public List<FlowAllocation> solve(List<SupplyNode> supply, List<DemandNode> demand, List<ArcCost> arcs) {
        Loader.loadNativeLibraries();
        MPSolver solver = MPSolver.createSolver("GLOP");
        if (solver == null) throw new IllegalStateException("Failed to create linear solver.");
        List<MPVariable> vars = new ArrayList<>();
        for (int i = 0; i < arcs.size(); i++) vars.add(solver.makeNumVar(0.0, Double.POSITIVE_INFINITY, "flow_" + i));
        for (SupplyNode node : supply) {
            MPConstraint c = solver.makeConstraint(node.amount(), node.amount());
            for (int i = 0; i < arcs.size(); i++) if (arcs.get(i).fromNode().equals(node.nodeId())) c.setCoefficient(vars.get(i), 1.0);
        }
        for (DemandNode node : demand) {
            MPConstraint c = solver.makeConstraint(node.amount(), node.amount());
            for (int i = 0; i < arcs.size(); i++) if (arcs.get(i).toNode().equals(node.nodeId())) c.setCoefficient(vars.get(i), 1.0);
        }
        MPObjective objective = solver.objective();
        for (int i = 0; i < arcs.size(); i++) objective.setCoefficient(vars.get(i), arcs.get(i).cost());
        objective.setMinimization();
        if (solver.solve() != MPSolver.ResultStatus.OPTIMAL) throw new IllegalStateException("Transportation LP did not solve.");
        List<FlowAllocation> result = new ArrayList<>();
        for (int i = 0; i < arcs.size(); i++) {
            int quantity = (int)Math.round(vars.get(i).solutionValue());
            if (quantity > 0) result.add(new FlowAllocation(arcs.get(i).fromNode(), null, arcs.get(i).toNode(), quantity, arcs.get(i).cost()));
        }
        return result;
    }
}
