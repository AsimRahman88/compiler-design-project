import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public final class SymTabPrinter {
    // Column widths (content between the outer pipes)
    private static final int OUTER_WIDTH  = 83;
    private static final int NESTED_WIDTH = 75;
    private static final int SUB_WIDTH    = 66;

    private SymTabPrinter() {}

    public static void write(SymTab root, Writer out) throws IOException {
        BufferedWriter bw = new BufferedWriter(out);
        Set<SymTab> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        writeGlobalTable(root, bw, seen);
        bw.flush();
    }

    // =========================================================================
    // Top-level (global) table
    // =========================================================================
    private static void writeGlobalTable(SymTab table, BufferedWriter bw, Set<SymTab> seen)
            throws IOException {
        if (table == null || !seen.add(table)) return;

        outerBorder(bw);
        outerRowRaw(bw, "table: " + table.name);
        outerBorder(bw);

        for (SymTabEntry entry : table.entries) {
            if (entry.kind == SemTabEntryKind.CLASS) {
                outerRowRaw(bw, String.format("%-9s | %-67s", "class", entry.name));
                writeClassNested(entry.link, bw, seen);
            } else if (entry.kind == SemTabEntryKind.FUNCTION) {
                outerRowRaw(bw, String.format("%-9s | %-11s | %-47s",
                        "function", entry.name, formatFunctionSignature(entry)));
                writeFreeFunctionNested(entry.link, bw, seen);
            } else if (entry.kind == SemTabEntryKind.PROGRAM) {
                String sig = shouldPrintProgramSignature(table, entry)
                        ? formatFunctionSignature(entry) : "";
                if (sig.isEmpty()) {
                    outerRowRaw(bw, String.format("%-11s | %-65s", "function", entry.name));
                } else {
                    outerRowRaw(bw, String.format("%-9s | %-11s | %-47s",
                            "function", entry.name, sig));
                }
                writeFreeFunctionNested(entry.link, bw, seen);
            }
        }

        outerBorder(bw);
        bw.newLine();
    }

    private static void writeClassNested(SymTab table, BufferedWriter bw, Set<SymTab> seen)
            throws IOException {
        if (table == null || !seen.add(table)) return;

        nestedBorder(bw);
        nestedRowRaw(bw, scopeSizeHeader("table: " + table.name, classScopeSize(table)));
        nestedBorder(bw);

        if (table.inheritedTables.isEmpty()) {
            nestedRowExact(bw, String.format("%-10s | %-11s | %-44s", "inherit", "none", ""));
        } else {
            for (SymTab inherited : table.inheritedTables) {
                nestedRowExact(bw, String.format("%-10s | %-11s | %-44s",
                        "inherit", inherited.name, ""));
            }
        }

        for (SymTabEntry entry : table.entries) {
            if (entry.kind == SemTabEntryKind.VARIABLE) {
                nestedRowExact(bw, String.format("%-8s | %-12s | %-18s | %-8s | %-4d | %-6d",
                        "data", entry.name, formatVarType(entry),
                        safe(entry.visibility), entry.memSize, entry.memOffset));
            } else if (entry.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL
                    || entry.kind == SemTabEntryKind.MEMBER_FUNCTION_DEF) {
                nestedRowExact(bw, String.format("%-8s | %-12s | %-30s | %-8s",
                        "function", entry.name, formatFunctionSignature(entry),
                        safe(entry.visibility)));
                writeMemberFunctionSub(entry.link, bw, seen);
            }
        }

        nestedBorder(bw);
    }

    private static void writeFreeFunctionNested(SymTab table, BufferedWriter bw, Set<SymTab> seen)
            throws IOException {
        if (table == null || !seen.add(table)) return;

        nestedBorder(bw);
        nestedRowRaw(bw, scopeSizeHeader("table: " + table.name, funcScopeSize(table)));
        nestedBorder(bw);

        for (SymTabEntry entry : table.entries) {
            if (entry.kind == SemTabEntryKind.VARIABLE || entry.kind == SemTabEntryKind.PARAMETER) {
                String kind = entry.kind == SemTabEntryKind.PARAMETER ? "param" : "local";
                nestedRowExact(bw, String.format("%-8s | %-12s | %-24s | %-8d | %-7d",
                        kind, entry.name, formatVarType(entry),
                        entry.memSize, entry.memOffset));
            }
        }

        nestedBorder(bw);
    }

    private static void writeMemberFunctionSub(SymTab table, BufferedWriter bw, Set<SymTab> seen)
            throws IOException {
        if (table == null || !seen.add(table)) return;

        subBorder(bw);
        subRowRaw(bw, scopeSizeHeader("table: " + table.name, funcScopeSize(table), SUB_WIDTH - 4));
        subBorder(bw);

        for (SymTabEntry entry : table.entries) {
            if (entry.kind == SemTabEntryKind.PARAMETER) {
                subRowRaw(bw, String.format("%-6s | %-12s | %-14s | %-6d | %-6d",
                        "param", entry.name, formatVarType(entry),
                        entry.memSize, entry.memOffset));
            } else if (entry.kind == SemTabEntryKind.VARIABLE) {
                subRowRaw(bw, String.format("%-6s | %-12s | %-14s | %-6d | %-6d",
                        "local", entry.name, formatVarType(entry),
                        entry.memSize, entry.memOffset));
            }
        }

        subBorder(bw);
    }

    // =========================================================================
    // Scope-size helpers
    // =========================================================================

    /** Sum of all VARIABLE entry memSizes in a class table. */
    private static int classScopeSize(SymTab table) {
        if (table == null) return 0;
        int total = 0;
        for (SymTabEntry e : table.entries)
            if (e.kind == SemTabEntryKind.VARIABLE) total += e.memSize;
        return total;
    }

    /** Sum of PARAMETER + VARIABLE entry memSizes in a function/main table. */
    private static int funcScopeSize(SymTab table) {
        if (table == null) return 0;
        int total = 0;
        for (SymTabEntry e : table.entries)
            if (e.kind == SemTabEntryKind.VARIABLE || e.kind == SemTabEntryKind.PARAMETER)
                total += e.memSize;
        return total;
    }


    private static String scopeSizeHeader(String tableLabel, int scopeSize, int inner) {
        String right = "scope size: " + scopeSize;
        int leftWidth = inner - right.length() - 1; // -1 for the space separator
        if (leftWidth < 0) leftWidth = 0;
        return String.format("%-" + leftWidth + "s %s", tableLabel, right);
    }

    private static String scopeSizeHeader(String tableLabel, int scopeSize) {
        return scopeSizeHeader(tableLabel, scopeSize, NESTED_WIDTH - 4);
    }

    // =========================================================================
    // Type formatting
    // =========================================================================
    private static String formatFunctionSignature(SymTabEntry entry) {
        if (entry.kind == SemTabEntryKind.PROGRAM) {
            StringBuilder sb = new StringBuilder("(");
            if (entry.paramTypes != null) {
                for (int i = 0; i < entry.paramTypes.size(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(formatTypeSpec(entry.paramTypes.get(i)));
                }
            }
            sb.append("):");
            return sb.toString();
        }

        StringBuilder sb = new StringBuilder("(");
        if (entry.paramTypes != null) {
            for (int i = 0; i < entry.paramTypes.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(formatTypeSpec(entry.paramTypes.get(i)));
            }
        }
        String ret = formatBaseType(entry.type);
        if (ret.isEmpty()) {
            sb.append("):");
        } else if ("int".equals(ret) || "float".equals(ret) || "void".equals(ret)) {
            sb.append("):").append(ret);
        } else {
            sb.append("): ").append(ret);
        }
        return sb.toString();
    }

    private static String formatVarType(SymTabEntry entry) {
        StringBuilder sb = new StringBuilder(formatBaseType(entry.type));
        if (entry.dimensions != null) {
            for (Integer d : entry.dimensions) {
                sb.append("[");
                if (d != null && d >= 0) sb.append(d);
                sb.append("]");
            }
        }
        return sb.toString();
    }

    private static String formatTypeSpec(String spec) {
        if (spec == null || spec.isEmpty()) return "";
        int idx = spec.indexOf('[');
        if (idx < 0) return formatBaseType(spec);
        return formatBaseType(spec.substring(0, idx)) + spec.substring(idx);
    }

    private static String formatBaseType(String t) {
        if (t == null) return "";
        return switch (t) {
            case "integer" -> "int";
            case "float"   -> "float";
            case "void"    -> "void";
            default        -> t.toUpperCase();
        };
    }

    private static String safe(String s) { return s == null ? "" : s; }

    private static boolean shouldPrintProgramSignature(SymTab globalTable, SymTabEntry programEntry) {
        if (programEntry == null) return false;
        if (globalTable != null) {
            for (SymTabEntry e : globalTable.entries)
                if (e != null && e.kind == SemTabEntryKind.CLASS) return false;
        }
        return !programEntry.paramTypes.isEmpty() || !formatBaseType(programEntry.type).isEmpty();
    }

    // =========================================================================
    // Border / row emitters
    // =========================================================================
    private static void outerBorder(BufferedWriter bw) throws IOException {
        bw.write("=".repeat(OUTER_WIDTH));
        bw.newLine();
    }

    private static void nestedBorder(BufferedWriter bw) throws IOException {
        bw.write("|    " + "=".repeat(NESTED_WIDTH) + "  |");
        bw.newLine();
    }

    private static void subBorder(BufferedWriter bw) throws IOException {
        bw.write("|    |     " + "=".repeat(SUB_WIDTH) + "  |  |");
        bw.newLine();
    }

    private static void outerRowRaw(BufferedWriter bw, String content) throws IOException {
        int inner = OUTER_WIDTH - 4;
        bw.write("| " + pad(trim(content, inner), inner) + " |");
        bw.newLine();
    }

    private static void nestedRowRaw(BufferedWriter bw, String content) throws IOException {
        int inner = NESTED_WIDTH - 4;
        bw.write("|    | " + pad(trim(content, inner), inner) + " |  |");
        bw.newLine();
    }

    private static void nestedRowExact(BufferedWriter bw, String content) throws IOException {
        // pad/trim to exactly NESTED_WIDTH-4 = 71 chars
        int inner = NESTED_WIDTH - 4;
        bw.write("|    | " + pad(trim(content, inner), inner) + " |  |");
        bw.newLine();
    }

    private static void subRowRaw(BufferedWriter bw, String content) throws IOException {
        int inner = SUB_WIDTH - 4;
        bw.write("|    |     | " + pad(trim(content, inner), inner) + " |  |  |");
        bw.newLine();
    }

    private static String pad(String s, int width) {
        return String.format("%-" + width + "s", s);
    }

    private static String trim(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }
}
