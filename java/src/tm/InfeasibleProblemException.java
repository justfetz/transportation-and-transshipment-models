package tm;

/** Demand cannot be met with the declared arcs. */
public class InfeasibleProblemException extends RuntimeException {
    public InfeasibleProblemException(String message) { super(message); }
}
