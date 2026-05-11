import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class SemanticIssueReporter {
    private SemanticIssueReporter() {
    }

    public static void write(List<SemanticIssue> rawIssues, Writer out) throws IOException {
        BufferedWriter bw = new BufferedWriter(out);
        List<SemanticIssue> normalized = normalize(rawIssues);

        for (SemanticIssue issue : normalized) {
            bw.write(toReportLine(issue));
            bw.newLine();
        }
        bw.flush();
    }

    public static List<SemanticIssue> normalize(List<SemanticIssue> rawIssues) {
        if (rawIssues == null || rawIssues.isEmpty()) {
            return Collections.emptyList();
        }

        List<SemanticIssue> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (SemanticIssue raw : rawIssues) {
            SemanticIssue norm = normalizeOne(raw);
            if (norm == null) continue;

            String key = norm.code + "|" + norm.severity + "|" + norm.message + "|" + norm.line + "|" + norm.col;
            if (seen.add(key)) {
                result.add(norm);
            }
        }

        result.sort(Comparator
                .comparingInt((SemanticIssue i) -> i.line > 0 ? i.line : Integer.MAX_VALUE)
                .thenComparingInt(i -> i.col > 0 ? i.col : Integer.MAX_VALUE)
                .thenComparingInt(i -> majorCode(i.code))
                .thenComparingInt(i -> minorCode(i.code))
                .thenComparing(i -> i.message));

        return result;
    }

    private static SemanticIssue normalizeOne(SemanticIssue raw) {
        if (raw == null) return null;

        String code = raw.code == null ? "" : raw.code.trim();
        String severity = normalizeSeverity(raw.severity);
        String message = raw.message == null ? "" : raw.message.trim();

        code = remapCode(code, message);
        if (!isAllowedCode(code)) {
            return null;
        }

        severity = expectedSeverity(code);
        String finalMessage = canonicalMessage(code);

        return new SemanticIssue(code, severity, finalMessage, raw.line, raw.col);
    }

    private static String remapCode(String code, String message) {
        String msg = message == null ? "" : message.toLowerCase(Locale.ROOT);

        switch (code) {
            case "13.4":
                return "";
            case "14.2":
                return "14.1";

            default:
                break;
        }

        if (("6.1".equals(code) || "6.2".equals(code))) return code;
        if (msg.contains("undeclared class")) return "11.5";
        if (msg.contains("undeclared member variable") || msg.contains("undeclared data member")) return "11.2";
        if (msg.contains("undeclared member function") && !msg.contains("definition")) return "11.3";
        if (msg.contains("undeclared/undefined free function") || msg.contains("undeclared free function")) return "11.4";
        if (msg.contains("wrong number of parameters")) return "12.1";
        if (msg.contains("wrong type of parameters")) return "12.2";
        if (msg.contains("wrong number of dimensions")) {
            if (msg.contains("array parameter")) return "13.3";
            return "13.1";
        }
        if (msg.contains("array index")) return "13.2";
        if (msg.contains("circular class dependency")) return "14.1";
        if (msg.contains("\".\" operator used on non-class type") || msg.contains("dot operator used on non-class type")) {
            return "15.1";
        }
        if (msg.contains("type error in assignment")) return "10.2";
        if (msg.contains("type error in return")) return "10.3";
        if (msg.contains("type error in expression")) return "10.1";

        return code;
    }

    private static boolean isAllowedCode(String code) {
        return switch (code) {
            case "6.1", "6.2",
                    "8.1", "8.2", "8.3", "8.4", "8.5", "8.6",
                    "9.1", "9.2", "9.3",
                    "10.1", "10.2", "10.3",
                    "11.1", "11.2", "11.3", "11.4", "11.5",
                    "12.1", "12.2",
                    "13.1", "13.2", "13.3",
                    "14.1",
                    "15.1" -> true;
            default -> false;
        };
    }

    private static String expectedSeverity(String code) {
        return switch (code) {
            case "8.5", "8.6", "9.1", "9.2", "9.3" -> "warning";
            default -> "error";
        };
    }

    private static String canonicalMessage(String code) {
        return switch (code) {
            case "6.1" -> "undeclared member function definition";
            case "6.2" -> "undefined member function declaration";

            case "8.1" -> "multiply declared class";
            case "8.2" -> "multiply declared free function";
            case "8.3" -> "multiply declared data member in class";
            case "8.4" -> "multiply declared variable in function";
            case "8.5" -> "shadowed inherited data member";
            case "8.6" -> "local variable in a member function shadows a data member of its class";

            case "9.1" -> "Overloaded free function";
            case "9.2" -> "Overloaded member function";
            case "9.3" -> "Overridden member function";

            case "10.1" -> "Type error in expression";
            case "10.2" -> "Type error in assignment statement";
            case "10.3" -> "Type error in return statement";

            case "11.1" -> "Undeclared local variable";
            case "11.2" -> "Undeclared member variable";
            case "11.3" -> "Undeclared member function";
            case "11.4" -> "Undeclared/undefined free function";
            case "11.5" -> "Undeclared class";

            case "12.1" -> "Function call with wrong number of parameters";
            case "12.2" -> "Function call with wrong type of parameters";

            case "13.1" -> "Use of array with wrong number of dimensions";
            case "13.2" -> "Array index is not an integer";
            case "13.3" -> "Array parameter using wrong number of dimensions";

            case "14.1" -> "Circular class dependency";

            case "15.1" -> "\".\" operator used on non-class type";

            default -> null;
        };
    }

    private static String normalizeSeverity(String severity) {
        if (severity == null) return "error";
        String s = severity.trim().toLowerCase(Locale.ROOT);
        return "warning".equals(s) ? "warning" : "error";
    }

    private static String toReportLine(SemanticIssue issue) {
        if (issue.line > 0) {
            return String.format("%s [%s] %s (line %d, col %d)",
                    issue.code,
                    issue.severity,
                    issue.message,
                    issue.line,
                    issue.col);
        }
        return String.format("%s [%s] %s",
                issue.code,
                issue.severity,
                issue.message);
    }

    private static int majorCode(String code) {
        String[] parts = code.split("\\.");
        try {
            return Integer.parseInt(parts[0]);
        } catch (Exception e) {
            return Integer.MAX_VALUE;
        }
    }

    private static int minorCode(String code) {
        String[] parts = code.split("\\.");
        if (parts.length < 2) return Integer.MAX_VALUE;
        try {
            return Integer.parseInt(parts[1]);
        } catch (Exception e) {
            return Integer.MAX_VALUE;
        }
    }

    public static void sortIssuesInPlace(List<SemanticIssue> issues) {
        if (issues == null) return;
        List<SemanticIssue> normalized = normalize(issues);
        issues.clear();
        issues.addAll(normalized);
    }
}
