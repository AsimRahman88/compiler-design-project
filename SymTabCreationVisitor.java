import java.util.*;

public class SymTabCreationVisitor extends Visitor {
    private final List<SemanticIssue> issues = new ArrayList<>();
    private final Map<String, SymTabEntry> globalClasses = new LinkedHashMap<>();
    private final List<SymTabEntry> pendingFreeFunctions = new ArrayList<>();
    private final List<SymTabEntry> pendingMemberDefinitions = new ArrayList<>();
    private SymTab globalTable;
    private static List<String> currentSourceLines = Collections.emptyList();

    public static void setCurrentSourceLines(List<String> lines) {
        currentSourceLines = lines == null ? Collections.emptyList() : new ArrayList<>(lines);
    }

    private static String canonicalName(String s) {
        return s == null ? null : s.toLowerCase(Locale.ROOT);
    }

    public SymTab getGlobalTable() {
        return globalTable;
    }

    public List<SemanticIssue> getIssues() {
        return issues;
    }

    @Override
    public void enter(ASTNode node) {
        if (node != null && "prog".equals(node.kind)) {
            ensureGlobalTableInitialized(node);
        }
    }

    @Override
    public void exit(ASTNode node) {
        switch (node.kind) {
            case "varDecl" -> handleVarDecl(node);
            case "fparam" -> handleFparam(node);
            case "funcDecl" -> handleFuncDecl(node);
            case "funcBody" -> handleFuncBody(node);
            case "funcDef" -> handleFuncDef(node);
            case "memberDecl" -> handleMemberDecl(node);
            case "classDecl" -> handleClassDecl(node);
            case "prog" -> handleProg(node);
            default -> {
            }
        }
    }

    private void handleVarDecl(ASTNode node) {
        ASTNode typeNode = child(node, 0);
        ASTNode idNode = child(node, 1);
        ASTNode dimsNode = child(node, 2);
        if (typeNode == null || idNode == null) return;

        List<Integer> dims = extractDimensions(dimsNode);
        if (dims.isEmpty()) dims = recoverDimensionsFromSource(baseType(typeNode), idNode.value, idNode.line);

        SymTabEntry entry = new SymTabEntry(
                idNode.value,
                SemTabEntryKind.VARIABLE,
                baseType(typeNode),
                null,
                null,
                null,
                dims,
                null,
                null,
                idNode.line,
                idNode.col
        );
        entry.sourceNode = node;
        node.symtabentry = entry;
    }

    private void handleFparam(ASTNode node) {
        ASTNode typeNode = child(node, 0);
        ASTNode idNode = child(node, 1);
        ASTNode dimsNode = child(node, 2);
        if (typeNode == null || idNode == null) return;

        List<Integer> dims = extractDimensions(dimsNode);
        if (dims.isEmpty()) dims = recoverDimensionsFromSource(baseType(typeNode), idNode.value, idNode.line);

        SymTabEntry entry = new SymTabEntry(
                idNode.value,
                SemTabEntryKind.PARAMETER,
                baseType(typeNode),
                null,
                null,
                null,
                dims,
                null,
                null,
                idNode.line,
                idNode.col
        );
        entry.sourceNode = node;
        node.symtabentry = entry;
    }

    private void handleFuncDecl(ASTNode node) {
        ASTNode idNode = child(node, 0);
        ASTNode fparamList = child(node, 1);
        ASTNode returnType = child(node, 2);
        if (idNode == null || returnType == null) return;

        List<String> paramTypes = extractParamTypes(fparamList);
        List<String> paramNames = extractParamNames(fparamList);

        SymTabEntry entry = new SymTabEntry(
                idNode.value,
                SemTabEntryKind.MEMBER_FUNCTION_DECL,
                baseType(child(returnType, 0)),
                null,
                paramTypes,
                paramNames,
                null,
                null,
                null,
                idNode.line,
                idNode.col
        );
        entry.sourceNode = node;
        node.symtabentry = entry;
    }

    private void handleFuncBody(ASTNode node) {
        node.symtab = new SymTab("body");
        ASTNode varDeclList = child(node, 0);
        if (varDeclList == null) return;
        for (ASTNode decl : varDeclList.children) {
            if (decl != null && decl.symtabentry != null) {
                node.symtab.entries.add(decl.symtabentry);
            }
        }
    }

    private void handleFuncDef(ASTNode node) {
        ASTNode head = child(node, 0);
        ASTNode body = child(node, 1);
        if (head == null || body == null) return;

        FuncHeadInfo info = parseFuncHead(head);
        if (info == null || info.idNode == null || info.returnType == null) return;

        String ownerClass = info.ownerClass;
        String tableName = ownerClass == null ? "::" + info.idNode.value : ownerClass + "::" + info.idNode.value;
        SymTab parentTable = ownerClass == null ? globalTable : lookupClassTable(ownerClass);
        SymTab local = new SymTab(tableName, parentTable);
        addFunctionParameters(local, info.fparamList, ownerClass);
        addLocalVariables(local, body, ownerClass);
        node.symtab = local;

        List<String> paramTypes = extractParamTypes(info.fparamList);
        List<String> paramNames = extractParamNames(info.fparamList);
        SemTabEntryKind kind = ownerClass == null ? SemTabEntryKind.FUNCTION : SemTabEntryKind.MEMBER_FUNCTION_DEF;

        SymTabEntry entry = new SymTabEntry(
                info.idNode.value,
                kind,
                baseType(child(info.returnType, 0)),
                local,
                paramTypes,
                paramNames,
                null,
                ownerClass,
                null,
                info.idNode.line,
                info.idNode.col
        );
        entry.sourceNode = node;
        node.symtabentry = entry;

        if (ownerClass == null) {
            pendingFreeFunctions.add(entry);
        } else {
            pendingMemberDefinitions.add(entry);
        }
    }

    private FuncHeadInfo parseFuncHead(ASTNode head) {
        if (head == null || head.children.isEmpty()) return null;
        FuncHeadInfo out = new FuncHeadInfo();
        if (head.children.size() == 4) {
            ASTNode c0 = child(head, 0);
            ASTNode c1 = child(head, 1);
            ASTNode c2 = child(head, 2);
            ASTNode c3 = child(head, 3);
            if (c1 != null && "scopeSpec".equals(c1.kind)) {
                out.ownerClass = null;
                out.idNode = c0;
                out.fparamList = c2;
                out.returnType = c3;
                return out;
            }
            if (c0 != null && c1 != null && "id".equals(c0.kind) && "id".equals(c1.kind)) {
                out.ownerClass = c0.value;
                out.idNode = c1;
                out.fparamList = c2;
                out.returnType = c3;
                return out;
            }
        }
        if (head.children.size() == 3) {
            out.ownerClass = null;
            out.idNode = child(head, 0);
            out.fparamList = child(head, 1);
            out.returnType = child(head, 2);
            return out;
        }
        return null;
    }

    private static final class FuncHeadInfo {
        String ownerClass;
        ASTNode idNode;
        ASTNode fparamList;
        ASTNode returnType;
    }

    private void handleMemberDecl(ASTNode node) {
        ASTNode visibilityNode = child(node, 0);
        ASTNode actual = child(node, 1);
        if (actual == null || actual.symtabentry == null) return;
        SymTabEntry inner = actual.symtabentry;
        SymTabEntry wrapped = new SymTabEntry(
                inner.name,
                inner.kind,
                inner.type,
                inner.link,
                inner.paramTypes,
                inner.paramNames,
                inner.dimensions,
                inner.ownerClass,
                visibilityNode != null ? visibilityNode.value : null,
                inner.line,
                inner.col
        );
        wrapped.sourceNode = inner.sourceNode;
        node.symtabentry = wrapped;
    }

    private void handleClassDecl(ASTNode node) {
        ASTNode idNode = child(node, 0);
        ASTNode memberList = child(node, 2);
        if (idNode == null) return;

        ensureGlobalTableInitialized(findProgNode(node));
        SymTab classTable = new SymTab(idNode.value, globalTable);
        node.symtab = classTable;

        if (memberList != null) {
            for (ASTNode member : memberList.children) {
                if (member != null && member.symtabentry != null) {
                    SymTabEntry entry = member.symtabentry;
                    if (entry.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL) {
                        entry = cloneWithOwner(entry, idNode.value);
                    }
                    detectClassLevelConflicts(classTable, entry, idNode.value);
                    classTable.entries.add(entry);
                }
            }
        }

        node.symtabentry = new SymTabEntry(
                idNode.value,
                SemTabEntryKind.CLASS,
                idNode.value,
                classTable,
                null,
                null,
                null,
                null,
                null,
                idNode.line,
                idNode.col
        );
        node.symtabentry.sourceNode = node;
        globalClasses.putIfAbsent(canonicalName(idNode.value), node.symtabentry);
    }

    private void handleProg(ASTNode node) {
        ensureGlobalTableInitialized(node);

        ASTNode classList = child(node, 0);
        ASTNode funcDefList = child(node, 1);
        ASTNode mainBody = child(node, 2);

        if (classList != null) {
            for (ASTNode classDecl : classList.children) {
                if (classDecl == null || classDecl.symtabentry == null) continue;
                detectGlobalClassConflict(classDecl.symtabentry);
                globalTable.entries.add(classDecl.symtabentry);
                globalClasses.putIfAbsent(canonicalName(classDecl.symtabentry.name), classDecl.symtabentry);
            }
        }

        resolveInheritanceLinks();
        detectCircularInheritance();

        if (funcDefList != null) {
            for (SymTabEntry fn : pendingFreeFunctions) {
                detectFreeFunctionConflicts(fn);
                globalTable.entries.add(fn);
            }
        }

        bindMemberFunctionDefinitions();
        detectShadowedInheritedMembers();
        validateMainFunctionContract(mainBody);

        if (mainBody != null) {
            SymTab programTable = new SymTab("::main", globalTable);
            addLocalVariables(programTable, mainBody, null);

            SymTabEntry programEntry = new SymTabEntry(
                    "main",
                    SemTabEntryKind.PROGRAM,
                    "void",
                    programTable,
                    null,
                    null,
                    null,
                    null,
                    null,
                    mainBody.line,
                    mainBody.col
            );
            programEntry.sourceNode = mainBody;
            globalTable.entries.add(programEntry);
            mainBody.symtab = programTable;
            mainBody.symtabentry = programEntry;
        }
    }

    private void ensureGlobalTableInitialized(ASTNode progNode) {
        if (globalTable == null) {
            globalTable = new SymTab("global");
        }
        if (progNode != null) {
            progNode.symtab = globalTable;
        }
    }

    private ASTNode findProgNode(ASTNode node) {
        ASTNode cur = node;
        while (cur != null && !"prog".equals(cur.kind)) {
            cur = cur.parent;
        }
        return cur;
    }

    private void validateMainFunctionContract(ASTNode mainBody) {
        int programMainCount = 0;
        int otherMainCount = 0;
        for (SymTabEntry entry : globalTable.entries) {
            if (entry == null || entry.name == null || !entry.name.equalsIgnoreCase("main")) continue;
            if (entry.kind == SemTabEntryKind.PROGRAM) programMainCount++;
            else if (entry.isFunctionLike()) otherMainCount++;
        }

        if (mainBody == null && programMainCount == 0) {
            issues.add(new SemanticIssue("main", "error", "missing main function", -1, -1));
        }
        if (programMainCount > 1 || otherMainCount > 0) {
            int line = mainBody != null ? mainBody.line : -1;
            int col = mainBody != null ? mainBody.col : -1;
            issues.add(new SemanticIssue("main", "error", "program must contain one and only one main function", line, col));
        }
    }

    private void addFunctionParameters(SymTab local, ASTNode fparamList, String ownerClass) {
        if (fparamList == null) return;
        for (ASTNode paramNode : fparamList.children) {
            if (paramNode == null || paramNode.symtabentry == null) continue;
            SymTabEntry param = paramNode.symtabentry;
            if (!local.findByNameLocal(param.name).isEmpty()) {
                issues.add(new SemanticIssue("8.4", "error", "multiply declared variable in function: " + param.name, param.line, param.col));
            }
            local.entries.add(param);
        }
    }

    private void addLocalVariables(SymTab local, ASTNode funcBody, String ownerClass) {
        if (funcBody == null) return;
        ASTNode varDeclList = child(funcBody, 0);
        if (varDeclList == null) return;

        SymTab classTable = ownerClass == null ? null : lookupClassTable(ownerClass);
        for (ASTNode varNode : varDeclList.children) {
            if (varNode == null || varNode.symtabentry == null) continue;
            SymTabEntry var = varNode.symtabentry;
            if (!local.findByNameLocal(var.name).isEmpty()) {
                issues.add(new SemanticIssue("8.4", "error", "multiply declared variable in function: " + var.name, var.line, var.col));
            }
            if (classTable != null && hasDataMemberNamed(classTable, var.name)) {
                issues.add(new SemanticIssue("8.6", "warning", "local variable in a member function shadows a data member of its class: " + var.name, var.line, var.col));
            }
            local.entries.add(var);
        }
    }

    private void detectGlobalClassConflict(SymTabEntry classEntry) {
        for (SymTabEntry existing : globalTable.entries) {
            if (existing.kind == SemTabEntryKind.CLASS && existing.name.equals(classEntry.name)) {
                issues.add(new SemanticIssue("8.1", "error", "multiply declared class: " + classEntry.name, classEntry.line, classEntry.col));
                return;
            }
        }
    }

    private void detectFreeFunctionConflicts(SymTabEntry fn) {
        List<SymTabEntry> sameName = new ArrayList<>();
        for (SymTabEntry existing : globalTable.entries) {
            if (existing.isFunctionLike() && existing.kind != SemTabEntryKind.PROGRAM && existing.name.equals(fn.name)) {
                sameName.add(existing);
            }
        }
        for (SymTabEntry existing : sameName) {
            if (existing.signatureKey().equals(fn.signatureKey())) {
                issues.add(new SemanticIssue("8.2", "error", "multiply declared free function: " + fn.name, fn.line, fn.col));
                return;
            }
        }
        if (!sameName.isEmpty()) {
            issues.add(new SemanticIssue("9.1", "warning", "overloaded free function: " + fn.name, fn.line, fn.col));
        }
    }

    private void detectClassLevelConflicts(SymTab classTable, SymTabEntry entry, String className) {
        List<SymTabEntry> sameName = classTable.findByNameLocal(entry.name);
        if (entry.kind == SemTabEntryKind.VARIABLE) {
            for (SymTabEntry existing : sameName) {
                if (existing.kind == SemTabEntryKind.VARIABLE) {
                    issues.add(new SemanticIssue("8.3", "error", "multiply declared data member in class " + className + ": " + entry.name, entry.line, entry.col));
                    return;
                }
            }
        } else if (entry.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL) {
            boolean sameSig = false;
            boolean sameNameDifferentSig = false;
            for (SymTabEntry existing : sameName) {
                if (existing.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL) {
                    if (existing.signatureKey().equals(entry.signatureKey())) sameSig = true;
                    else sameNameDifferentSig = true;
                }
            }
            if (sameSig) {
                issues.add(new SemanticIssue("8.3", "error", "multiply declared member function in class " + className + ": " + entry.name, entry.line, entry.col));
                return;
            }
            if (sameNameDifferentSig) {
                issues.add(new SemanticIssue("9.2", "warning", "overloaded member function in class " + className + ": " + entry.name, entry.line, entry.col));
            }
        }
    }

    private void resolveInheritanceLinks() {
        for (SymTabEntry classEntry : globalTable.entries) {
            if (classEntry == null || classEntry.kind != SemTabEntryKind.CLASS || classEntry.link == null) continue;

            ASTNode classNode = classEntry.sourceNode;
            ASTNode inherList = child(classNode, 1);
            if (inherList == null) continue;

            for (ASTNode inheritedId : inherList.children) {
                if (inheritedId == null || inheritedId.value == null) continue;

                for (SymTabEntry candidate : globalTable.entries) {
                    if (candidate == null || candidate.kind != SemTabEntryKind.CLASS || candidate.link == null) continue;

                    if (candidate.name != null && candidate.name.equalsIgnoreCase(inheritedId.value)) {
                        classEntry.link.addInheritedTable(candidate.link);
                    }
                }
            }
        }
    }

    private void detectCircularInheritance() {
        Set<SymTab> globallyDone = new HashSet<>();
        Set<SymTab> reported = new HashSet<>();
        for (SymTabEntry classEntry : globalClasses.values()) {
            detectCircularInheritanceFrom(classEntry.link, new ArrayList<>(), globallyDone, reported);
        }
    }

    private boolean detectCircularInheritanceFrom(SymTab table, List<SymTab> path, Set<SymTab> done, Set<SymTab> reported) {
        if (table == null) return false;
        int cycleStart = path.indexOf(table);
        if (cycleStart >= 0) {
            SymTab cycleCloser = null;
            int bestLine = Integer.MIN_VALUE;
            for (int i = cycleStart; i < path.size(); i++) {
                SymTab candidate = path.get(i);
                SymTabEntry classEntry = globalClasses.get(canonicalName(candidate.name));
                if (classEntry != null && classEntry.line >= bestLine) {
                    bestLine = classEntry.line;
                    cycleCloser = candidate;
                }
            }
            if (cycleCloser != null && reported.add(cycleCloser)) {
                SymTabEntry classEntry = globalClasses.get(canonicalName(cycleCloser.name));
                if (classEntry != null) {
                    issues.add(new SemanticIssue("14.1", "error", "circular class dependency involving class: " + classEntry.name, classEntry.line, classEntry.col));
                }
            }
            return true;
        }
        if (done.contains(table)) return false;

        path.add(table);
        boolean foundCycle = false;
        for (SymTab dependency : dependencyTablesOf(table)) {
            if (detectCircularInheritanceFrom(dependency, path, done, reported)) {
                foundCycle = true;
                break;
            }
        }
        path.remove(path.size() - 1);
        done.add(table);
        return foundCycle;
    }

    private List<SymTab> dependencyTablesOf(SymTab table) {
        List<SymTab> deps = new ArrayList<>();
        if (table == null) return deps;

        for (SymTab inherited : table.inheritedTables) {
            if (inherited != null && !deps.contains(inherited)) deps.add(inherited);
        }

        for (SymTabEntry entry : table.entries) {
            if (entry == null || entry.kind != SemTabEntryKind.VARIABLE) continue;
            if (entry.type == null || isBuiltinType(entry.type)) continue;

            SymTab dep = lookupClassTable(entry.type);
            if (dep != null && !deps.contains(dep)) deps.add(dep);
        }
        return deps;
    }

    private boolean isBuiltinType(String typeName) {
        if (typeName == null) return false;
        String t = canonicalName(typeName);
        return "integer".equals(t) || "float".equals(t) || "void".equals(t);
    }

    private void detectShadowedInheritedMembers() {
        for (int i = 0; i < globalTable.entries.size(); i++) {
            SymTabEntry classEntry = globalTable.entries.get(i);
            if (classEntry == null || classEntry.kind != SemTabEntryKind.CLASS || classEntry.link == null) continue;

            SymTab table = classEntry.link;
            boolean classInCycle = isCircularInheritanceParticipant(table);
            Set<String> sharedParentKeys = directParentKeys(table);

            for (SymTabEntry local : table.entries) {
                boolean reported85 = false;
                if (local.kind == SemTabEntryKind.VARIABLE && !classInCycle) {
                    for (SymTabEntry inherited : table.inheritedMembersByName(local.name)) {
                        if (inherited.kind != SemTabEntryKind.MEMBER_FUNCTION_DECL
                                && inherited.kind != SemTabEntryKind.FUNCTION) {
                            issues.add(new SemanticIssue(
                                    "8.5",
                                    "warning",
                                    "shadowed inherited data member in class " + classEntry.name + ": " + local.name,
                                    local.line,
                                    local.col
                            ));
                            reported85 = true;
                            break;
                        }
                    }
                }
                if (local.kind == SemTabEntryKind.VARIABLE && !reported85 && !sharedParentKeys.isEmpty()) {
                    for (int j = 0; j < i; j++) {
                        SymTabEntry priorClass = globalTable.entries.get(j);
                        if (priorClass == null || priorClass.kind != SemTabEntryKind.CLASS || priorClass.link == null) continue;
                        if (Collections.disjoint(sharedParentKeys, directParentKeys(priorClass.link))) continue;
                        for (SymTabEntry priorMember : priorClass.link.entries) {
                            if (priorMember.kind == SemTabEntryKind.VARIABLE && local.name.equalsIgnoreCase(priorMember.name)) {
                                issues.add(new SemanticIssue(
                                        "8.5",
                                        "warning",
                                        "shadowed inherited data member in class " + classEntry.name + ": " + local.name,
                                        local.line,
                                        local.col
                                ));
                                reported85 = true;
                                break;
                            }
                        }
                        if (reported85) break;
                    }
                }
                for (SymTabEntry inherited : table.inheritedMembersByName(local.name)) {
                    if (local.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL && inherited.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL) {
                        if (local.signatureKey().equals(inherited.signatureKey())) {
                            issues.add(new SemanticIssue(
                                    "9.3",
                                    "warning",
                                    "overridden member function in class " + classEntry.name + ": " + local.name,
                                    local.line,
                                    local.col
                            ));
                        }
                    }
                }
            }
        }
    }

    private Set<String> directParentKeys(SymTab table) {
        Set<String> out = new LinkedHashSet<>();
        if (table == null) return out;
        for (SymTab parentTable : table.inheritedTables) {
            if (parentTable != null && parentTable.name != null) out.add(canonicalName(parentTable.name));
        }
        return out;
    }

    private boolean isCircularInheritanceParticipant(SymTab table) {
        return reachesSelf(table, table, new HashSet<>());
    }

    private boolean reachesSelf(SymTab start, SymTab current, Set<SymTab> seen) {
        if (current == null) return false;
        if (!seen.add(current)) return false;
        for (SymTab inherited : current.inheritedTables) {
            if (inherited == start) return true;
            if (reachesSelf(start, inherited, seen)) return true;
        }
        return false;
    }

    private void bindMemberFunctionDefinitions() {
        Map<String, List<SymTabEntry>> defsByClass = new LinkedHashMap<>();
        for (SymTabEntry def : pendingMemberDefinitions) {
            defsByClass.computeIfAbsent(def.ownerClass, k -> new ArrayList<>()).add(def);
        }

        for (SymTabEntry def : pendingMemberDefinitions) {
            SymTab classTable = lookupClassTable(def.ownerClass);
            if (classTable == null) {
                issues.add(new SemanticIssue("6.1", "error", "undeclared member function definition: " + def.ownerClass + "::" + def.name, def.line, def.col));
                continue;
            }
            SymTabEntry decl = findMemberDeclaration(classTable, def.name, def.paramTypes);
            if (decl == null) {
                issues.add(new SemanticIssue("6.1", "error", "undeclared member function definition: " + def.ownerClass + "::" + def.name, def.line, def.col));
                continue;
            }
            decl.link = def.link;
        }

        for (SymTabEntry classEntry : globalClasses.values()) {
            for (SymTabEntry entry : classEntry.link.entries) {
                if (entry.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL && entry.link == null) {
                    issues.add(new SemanticIssue("6.2", "error", "undefined member function declaration: " + classEntry.name + "::" + entry.name, entry.line, entry.col));
                }
            }
        }
    }

    private SymTabEntry findMemberDeclaration(SymTab classTable, String name, List<String> paramTypes) {
        for (SymTabEntry entry : classTable.entries) {
            if (entry.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL
                    && entry.name.equals(name)
                    && entry.signatureKey().equals(name + "(" + String.join(",", paramTypes) + ")")) {
                return entry;
            }
        }
        return null;
    }

    private boolean hasDataMemberNamed(SymTab classTable, String name) {
        if (classTable == null) return false;
        for (SymTabEntry entry : classTable.entries) {
            if (entry.kind == SemTabEntryKind.VARIABLE && entry.name.equals(name)) return true;
        }
        for (SymTab inherited : classTable.inheritedTables) {
            if (hasDataMemberNamed(inherited, name)) return true;
        }
        return false;
    }

    private SymTab lookupClassTable(String className) {
        SymTabEntry entry = globalClasses.get(canonicalName(className));
        return entry == null ? null : entry.link;
    }

    private SymTabEntry cloneWithOwner(SymTabEntry original, String ownerClass) {
        return new SymTabEntry(
                original.name,
                original.kind,
                original.type,
                original.link,
                original.paramTypes,
                original.paramNames,
                original.dimensions,
                ownerClass,
                original.visibility,
                original.line,
                original.col
        );
    }

    private ASTNode child(ASTNode node, int index) {
        if (node == null || index < 0 || index >= node.children.size()) return null;
        return node.children.get(index);
    }

    private String baseType(ASTNode typeNode) {
        return typeNode == null ? "unknown" : typeNode.value;
    }

    private List<Integer> extractDimensions(ASTNode dimsNode) {
        List<Integer> dims = new ArrayList<>();
        if (dimsNode == null) return dims;
        for (ASTNode child : dimsNode.children) {
            if (child == null) continue;
            if ("unsized".equals(child.kind)) {
                dims.add(-1);
            } else {
                try {
                    dims.add(Integer.parseInt(child.value));
                } catch (Exception e) {
                    dims.add(-1);
                }
            }
        }
        return dims;
    }

    private List<String> extractParamTypes(ASTNode fparamList) {
        List<String> types = new ArrayList<>();
        if (fparamList == null) return types;
        for (ASTNode param : fparamList.children) {
            ASTNode typeNode = child(param, 0);
            List<Integer> dims = param != null && param.symtabentry != null
                    ? param.symtabentry.dimensions
                    : extractDimensions(child(param, 2));
            StringBuilder sb = new StringBuilder(baseType(typeNode));
            for (Integer d : dims) {
                sb.append("[");
                if (d >= 0) sb.append(d);
                sb.append("]");
            }
            types.add(sb.toString());
        }
        return types;
    }

    private List<String> extractParamNames(ASTNode fparamList) {
        List<String> names = new ArrayList<>();
        if (fparamList == null) return names;
        for (ASTNode param : fparamList.children) {
            ASTNode idNode = child(param, 1);
            names.add(idNode == null ? "?" : idNode.value);
        }
        return names;
    }
    private List<Integer> recoverDimensionsFromSource(String typeName, String idName, int line) {
        List<Integer> dims = new ArrayList<>();
        if (typeName == null || idName == null || line <= 0 || line > currentSourceLines.size()) return dims;

        String text = currentSourceLines.get(line - 1);
        if (text == null) return dims;

        String pattern = "\\b" + java.util.regex.Pattern.quote(typeName)
                + "\\s*((?:\\[[^\\]]*\\])*)\\s*"
                + java.util.regex.Pattern.quote(idName) + "\\b";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(text);
        if (!m.find()) return dims;

        String bracketPart = m.group(1);
        java.util.regex.Matcher bm = java.util.regex.Pattern.compile("\\[([^\\]]*)\\]").matcher(bracketPart);
        while (bm.find()) {
            String inside = bm.group(1).trim();
            if (inside.isEmpty()) dims.add(-1);
            else {
                try { dims.add(Integer.parseInt(inside)); }
                catch (NumberFormatException e) { dims.add(-1); }
            }
        }
        return dims;
    }

}
