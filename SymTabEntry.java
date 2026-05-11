import java.util.*;

public class SymTabEntry {
    public final String name;
    public final SemTabEntryKind kind;
    public final String type;
    public SymTab link;
    public final List<String> paramTypes;
    public final List<String> paramNames;
    public final List<Integer> dimensions;
    public final String ownerClass;
    public final String visibility;
    public final int line;
    public final int col;
    public ASTNode sourceNode;

    // Code-generation fields (mutable, set during code-gen phase)
    public int memSize   = 0;   // size in bytes
    public int memOffset = 0;   // offset from r14 (negative for stack vars; byte-offset within class for members)

    public SymTabEntry(
            String name,
            SemTabEntryKind kind,
            String type,
            SymTab link,
            List<String> paramTypes,
            List<String> paramNames,
            List<Integer> dimensions,
            String ownerClass,
            String visibility,
            int line,
            int col
    ) {
        this.name = name;
        this.kind = kind;
        this.type = type;
        this.link = link;
        this.paramTypes = paramTypes == null ? new ArrayList<>() : new ArrayList<>(paramTypes);
        this.paramNames = paramNames == null ? new ArrayList<>() : new ArrayList<>(paramNames);
        this.dimensions = dimensions == null ? new ArrayList<>() : new ArrayList<>(dimensions);
        this.ownerClass = ownerClass;
        this.visibility = visibility;
        this.line = line;
        this.col = col;
    }

    public boolean isFunctionLike() {
        return kind == SemTabEntryKind.FUNCTION
                || kind == SemTabEntryKind.MEMBER_FUNCTION_DECL
                || kind == SemTabEntryKind.MEMBER_FUNCTION_DEF
                || kind == SemTabEntryKind.PROGRAM;
    }

    public String signatureKey() {
        if (!isFunctionLike()) return name;
        return name + "(" + String.join(",", paramTypes) + ")";
    }

    public String displayType() {
        if (isFunctionLike()) {
            return type + " : " + (paramTypes.isEmpty() ? "nil" : String.join(", ", paramTypes));
        }
        if (!dimensions.isEmpty()) {
            StringBuilder sb = new StringBuilder(type);
            for (Integer d : dimensions) {
                sb.append("[");
                if (d != null && d >= 0) sb.append(d);
                sb.append("]");
            }
            return sb.toString();
        }
        return type;
    }

    public String displayKind() {
        return switch (kind) {
            case CLASS -> "class";
            case FUNCTION -> "function";
            case VARIABLE -> "variable";
            case PARAMETER -> "parameter";
            case MEMBER_FUNCTION_DECL -> "member function";
            case MEMBER_FUNCTION_DEF -> "member function";
            case PROGRAM -> "function";
        };
    }
}
