package tm;

/** Malformed or unbalanced problem input; the message tells the user what to fix. */
public class ProblemValidationException extends RuntimeException {
    public ProblemValidationException(String message) { super(message); }
}
