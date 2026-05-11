public class SemanticIssue {
    public final String code;
    public final String severity;
    public final String message;
    public final int line;
    public final int col;

    public SemanticIssue(String code, String severity, String message, int line, int col) {
        this.code = code;
        this.severity = severity;
        this.message = message;
        this.line = line;
        this.col = col;
    }

    public String toReportString() {
        if (line > 0) {
            return String.format("%s [%s] %s (line %d, col %d)",
                    code, severity, message, line, col);
        }
        return String.format("%s [%s] %s", code, severity, message);
    }

    @Override
    public String toString() {
        return toReportString();
    }
}