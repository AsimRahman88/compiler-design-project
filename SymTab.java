import java.util.*;

public class SymTab {
    public String name;
    public final SymTab parent;
    public final List<SymTabEntry> entries = new ArrayList<>();
    public final List<SymTab> inheritedTables = new ArrayList<>();

    public SymTab(String name) {
        this(name, null);
    }

    public SymTab(String name, SymTab parent) {
        this.name = name;
        this.parent = parent;
    }

    public void addInheritedTable(SymTab tab) {
        if (tab != null && !inheritedTables.contains(tab)) inheritedTables.add(tab);
    }

    public List<SymTabEntry> findByNameLocal(String name) {
        List<SymTabEntry> out = new ArrayList<>();
        for (SymTabEntry e : entries) {
            if (e.name != null && e.name.equalsIgnoreCase(name)) out.add(e);
        }
        return out;
    }

    public List<SymTabEntry> findByNameAndKindLocal(String name, SemTabEntryKind kind) {
        List<SymTabEntry> out = new ArrayList<>();
        for (SymTabEntry e : entries) {
            if (e.name.equals(name) && e.kind == kind) out.add(e);
        }
        return out;
    }

    public boolean hasExactFunctionSignature(String name, List<String> paramTypes) {
        String wanted = name + "(" + String.join(",", paramTypes) + ")";
        for (SymTabEntry e : entries) {
            if (e.isFunctionLike() && e.signatureKey().equals(wanted)) return true;
        }
        return false;
    }

    public List<SymTabEntry> inheritedMembersByName(String name) {
        List<SymTabEntry> out = new ArrayList<>();
        Set<SymTab> seen = new HashSet<>();
        collectInheritedMembersByName(this, name, out, seen);
        return out;
    }

    private static void collectInheritedMembersByName(SymTab table, String name, List<SymTabEntry> out, Set<SymTab> seen) {
        if (table == null || !seen.add(table)) return;
        for (SymTab inherited : table.inheritedTables) {
            for (SymTabEntry e : inherited.entries) {
                if (e.name != null && e.name.equalsIgnoreCase(name)) out.add(e);
            }
            collectInheritedMembersByName(inherited, name, out, seen);
        }
    }
}
