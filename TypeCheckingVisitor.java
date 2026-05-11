import java.util.*;

public class TypeCheckingVisitor extends Visitor {
    private final SymTab globalTable;
    private final List<SemanticIssue> issues;
    private final Map<String, SymTabEntry> classes = new LinkedHashMap<>();
    private final Map<String, List<SymTabEntry>> freeFunctionsByName = new LinkedHashMap<>();
    private final Deque<FunctionContext> functionStack = new ArrayDeque<>();
    private final IdentityHashMap<ASTNode, TypeInfo> types = new IdentityHashMap<>();

    private static String canonicalName(String s) {
        return s == null ? null : s.toLowerCase(Locale.ROOT);
    }

    public TypeCheckingVisitor(SymTab globalTable, List<SemanticIssue> sharedIssues) {
        this.globalTable = globalTable;
        this.issues = sharedIssues == null ? new ArrayList<>() : sharedIssues;

        if (globalTable != null) {
            for (SymTabEntry e : globalTable.entries) {
                if (e.kind == SemTabEntryKind.CLASS) {
                    classes.put(canonicalName(e.name), e);
                } else if (e.kind == SemTabEntryKind.FUNCTION) {
                    freeFunctionsByName.computeIfAbsent(canonicalName(e.name), k -> new ArrayList<>()).add(e);
                }
            }
        }
    }

    public List<SemanticIssue> getIssues() {
        return issues;
    }

    @Override
    public void enter(ASTNode node) {
        if ("funcDef".equals(node.kind)) {
            SymTabEntry fn = node.symtabentry;
            if (fn != null) {
                functionStack.push(new FunctionContext(fn, fn.link, fn.ownerClass));
            }
        } else if ("prog".equals(node.kind)) {
            SymTabEntry program = findProgramEntry();
            if (program != null) {
                functionStack.push(new FunctionContext(program, program.link, null));
            }
        }
    }

    @Override
    public void exit(ASTNode node) {
        switch (node.kind) {
            case "intnum" -> types.put(node, TypeInfo.scalar("integer", node));
            case "floatnum" -> types.put(node, TypeInfo.scalar("float", node));

            case "varDecl" -> checkDeclaredType(node);
            case "fparam" -> checkDeclaredType(node);
            case "returnType" -> checkReturnType(node);

            case "variable" -> {
                if (!isRightOfDot(node)) resolveVariableNode(node, null);
            }
            case "functionCall" -> {
                if (!isRightOfDot(node)) resolveFunctionCallNode(node, null);
            }
            case "dot" -> resolveDotNode(node);

            case "addOp" -> checkBinaryOp(node);
            case "multOp" -> checkBinaryOp(node);
            case "relExpr" -> checkRelExpr(node);
            case "factor" -> checkUnaryFactor(node);

            case "assignStat" -> checkAssignment(node);
            case "returnStat" -> checkReturn(node);
            case "readStat" -> checkRead(node);
            case "writeStat" -> consumeChild(node, 0);

            case "prog" -> {
                if (!functionStack.isEmpty()) functionStack.pop();
            }
            case "funcDef" -> {
                if (!functionStack.isEmpty()) functionStack.pop();
            }
            default -> {
            }
        }
    }

    private void detectShadowedInheritedMembers() {
        if (globalTable == null) return;

        for (SymTabEntry classEntry : globalTable.entries) {
            if (classEntry == null) continue;
            if (classEntry.kind != SemTabEntryKind.CLASS) continue;
            if (classEntry.link == null) continue;

            for (SymTabEntry member : classEntry.link.entries) {
                if (member == null) continue;
                if (member.kind != SemTabEntryKind.VARIABLE) continue;

                SymTabEntry inherited = lookupInheritedMemberVariableOnly(classEntry.link, member.name);
                if (inherited != null) {
                    issues.add(new SemanticIssue(
                            "8.5",
                            "error",
                            "shadowed inherited data member",
                            member.line,
                            member.col
                    ));
                }
            }
        }
    }

    private SymTabEntry lookupInheritedMemberVariableOnly(SymTab classTable, String name) {
        if (classTable == null) return null;

        Set<SymTab> seen = new HashSet<>();
        for (SymTab inherited : classTable.inheritedTables) {
            SymTabEntry found = lookupMemberVariableRecursive(inherited, name, seen);
            if (found != null) return found;
        }
        return null;
    }

    private void detectUndefinedMemberFunctions() {
        if (globalTable == null) return;

        for (SymTabEntry classEntry : globalTable.entries) {
            if (classEntry == null) continue;
            if (classEntry.kind != SemTabEntryKind.CLASS) continue;
            if (classEntry.link == null) continue;

            for (SymTabEntry member : classEntry.link.entries) {
                if (member == null) continue;
                if (member.kind != SemTabEntryKind.MEMBER_FUNCTION_DECL) continue;

                boolean foundDefinition = false;

                for (SymTabEntry e : globalTable.entries) {
                    if (e == null) continue;
                    if (e.kind != SemTabEntryKind.FUNCTION) continue;

                    boolean sameOwner =
                            member.ownerClass != null &&
                                    e.ownerClass != null &&
                                    member.ownerClass.equalsIgnoreCase(e.ownerClass);

                    boolean sameName =
                            member.name != null &&
                                    e.name != null &&
                                    member.name.equalsIgnoreCase(e.name);

                    boolean sameReturnType =
                            Objects.equals(canonicalName(member.type), canonicalName(e.type));

                    boolean sameParams = sameParamTypes(member.paramTypes, e.paramTypes);

                    if (sameOwner && sameName && sameReturnType && sameParams) {
                        foundDefinition = true;
                        break;
                    }
                }

                if (!foundDefinition) {
                    issues.add(new SemanticIssue(
                            "6.2",
                            "error",
                            "undefined member function declaration",
                            member.line,
                            member.col
                    ));
                }
            }
        }
    }

    private boolean sameParamTypes(List<String> a, List<String> b) {
        if (a == null || b == null) return a == b;
        if (a.size() != b.size()) return false;

        for (int i = 0; i < a.size(); i++) {
            TypeInfo ta = parseTypeSpec(a.get(i), null);
            TypeInfo tb = parseTypeSpec(b.get(i), null);

            if (!sameType(ta, tb)) return false;
        }
        return true;
    }

    private void checkDeclaredType(ASTNode node) {
        ASTNode typeNode = child(node, 0);
        if (typeNode == null || typeNode.value == null) return;
        if (isBuiltinType(typeNode.value)) return;

        if (!classes.containsKey(canonicalName(typeNode.value))) {
            issues.add(new SemanticIssue(
                    "11.5",
                    "error",
                    "Undeclared class: " + typeNode.value,
                    typeNode.line,
                    typeNode.col
            ));
        }
    }

    private void checkReturnType(ASTNode node) {
        ASTNode retNode = child(node, 0);
        if (retNode == null || retNode.value == null) return;
        if ("void".equals(retNode.kind) || isBuiltinType(retNode.value)) return;

        if (!classes.containsKey(canonicalName(retNode.value))) {
            issues.add(new SemanticIssue(
                    "11.5",
                    "error",
                    "Undeclared class: " + retNode.value,
                    retNode.line,
                    retNode.col
            ));
        }
    }

    private void checkBinaryOp(ASTNode node) {
        TypeInfo left = typeOf(child(node, 0));
        TypeInfo right = typeOf(child(node, 1));

        if (left.error || right.error) {
            types.put(node, TypeInfo.error(node));
            return;
        }

        String op = node.value == null ? node.kind : node.value;
        boolean logical = "or".equals(op) || "and".equals(op);

        if (!left.isScalar() || !right.isScalar() || !sameNumericScalarType(left, right)) {
            issues.add(new SemanticIssue("10.1", "error", "Type error in expression", bestLine(node), bestCol(node)));
            types.put(node, TypeInfo.error(node));
            return;
        }

        if (logical && !"integer".equals(left.baseType)) {
            issues.add(new SemanticIssue("10.1", "error", "Type error in expression", bestLine(node), bestCol(node)));
            types.put(node, TypeInfo.error(node));
            return;
        }

        types.put(node, TypeInfo.scalar(left.baseType, node));
    }

    private void checkRelExpr(ASTNode node) {
        TypeInfo left = typeOf(child(node, 0));
        TypeInfo right = typeOf(child(node, 2));

        if (left.error || right.error) {
            types.put(node, TypeInfo.error(node));
            return;
        }

        if (!left.isScalar() || !right.isScalar() || !sameNumericScalarType(left, right)) {
            issues.add(new SemanticIssue("10.1", "error", "Type error in expression", bestLine(node), bestCol(node)));
            types.put(node, TypeInfo.error(node));
            return;
        }

        types.put(node, TypeInfo.scalar("integer", node));
    }

    private void checkUnaryFactor(ASTNode node) {
        if (node.children.size() != 2) {
            if (node.children.size() == 1) {
                types.put(node, typeOf(child(node, 0)));
            }
            return;
        }

        ASTNode opNode = child(node, 0);
        TypeInfo operand = typeOf(child(node, 1));

        if (operand.error) {
            types.put(node, TypeInfo.error(node));
            return;
        }

        String op = opNode == null ? "" : opNode.kind;

        if ("not".equals(op)) {
            if (!operand.isScalar() || !"integer".equals(operand.baseType)) {
                issues.add(new SemanticIssue("10.1", "error", "Type error in expression", bestLine(node), bestCol(node)));
                types.put(node, TypeInfo.error(node));
                return;
            }
            types.put(node, TypeInfo.scalar("integer", node));
            return;
        }

        if ("sign".equals(op)) {
            if (!operand.isScalar() || !("integer".equals(operand.baseType) || "float".equals(operand.baseType))) {
                issues.add(new SemanticIssue("10.1", "error", "Type error in expression", bestLine(node), bestCol(node)));
                types.put(node, TypeInfo.error(node));
                return;
            }
            types.put(node, TypeInfo.scalar(operand.baseType, node));
        }
    }

    private void checkAssignment(ASTNode node) {
        ASTNode lhsNode = child(node, 0);
        TypeInfo lhs = typeOf(lhsNode);
        TypeInfo rhs = typeOf(child(node, 2));

        if (lhs.error || rhs.error) return;

        if (!sameType(lhs, rhs) || lhs.dimCount() > 0) {
            issues.add(new SemanticIssue(
                    "10.2",
                    "error",
                    "Type error in assignment statement",
                    bestLine(lhsNode != null ? lhsNode : node),
                    bestCol(lhsNode != null ? lhsNode : node)
            ));
        }
    }

    private void checkReturn(ASTNode node) {
        FunctionContext ctx = functionStack.peek();
        if (ctx == null) return;

        ASTNode exprNode = child(node, 0);
        TypeInfo expr = typeOf(exprNode);
        if (expr.error) return;

        if ("void".equals(ctx.function.type)) {
            issues.add(new SemanticIssue(
                    "10.3",
                    "error",
                    "Type error in return statement",
                    bestLine(exprNode != null ? exprNode : node),
                    bestCol(exprNode != null ? exprNode : node)
            ));
            return;
        }

        TypeInfo declared = TypeInfo.scalar(ctx.function.type, node);
        if (!isAssignable(declared, expr)) {
            issues.add(new SemanticIssue(
                    "10.3",
                    "error",
                    "Type error in return statement",
                    bestLine(exprNode != null ? exprNode : node),
                    bestCol(exprNode != null ? exprNode : node)
            ));
        }
    }

    private void checkRead(ASTNode node) {
        TypeInfo ti = typeOf(child(node, 0));
        if (!ti.error && ti.dimCount() > 0) {
            issues.add(new SemanticIssue("10.1", "error", "Type error in expression", bestLine(node), bestCol(node)));
        }
    }

    private void detectClassDependencyCycles() {
    }

    private TypeInfo resolveDotNode(ASTNode node) {
        ASTNode leftNode = child(node, 0);
        ASTNode rightNode = child(node, 1);

        TypeInfo left = typeOf(leftNode);
        if (left.error) {
            TypeInfo err = TypeInfo.error(node);
            types.put(node, err);
            return err;
        }

        if (!left.isClassScalar() || !classes.containsKey(canonicalName(left.baseType))) {
            issues.add(new SemanticIssue(
                    "15.1",
                    "error",
                    "\".\" operator used on non-class type",
                    bestLine(leftNode != null ? leftNode : node),
                    bestCol(leftNode != null ? leftNode : node)
            ));
            TypeInfo err = TypeInfo.error(node);
            types.put(node, err);
            return err;
        }

        TypeInfo resolved = resolveChainNode(rightNode, left.baseType);
        types.put(node, resolved);
        return resolved;
    }

    private TypeInfo resolveVariableNode(ASTNode node, String ownerClass) {
        ASTNode idNode = child(node, 0);
        ASTNode indexList = child(node, 1);

        boolean qualifiedAssignmentLhs = false;
        if (ownerClass == null) {
            qualifiedAssignmentLhs = isWithinQualifiedAssignmentLhs(node);
            ownerClass = ownerClassFromQualifiedAssignmentLhs(node);
        }

        if (idNode == null || idNode.value == null) {
            TypeInfo err = TypeInfo.error(node);
            types.put(node, err);
            return err;
        }

        if ("self".equalsIgnoreCase(idNode.value)) {
            if (ownerClass != null) {
                issues.add(new SemanticIssue(
                        "15.2",
                        "error",
                        "invalid use of self with . operator",
                        idNode.line,
                        idNode.col
                ));
                TypeInfo err = TypeInfo.error(node);
                types.put(node, err);
                return err;
            }

            String currentOwner = currentOwnerClass();
            if (currentOwner != null) {
                TypeInfo info = TypeInfo.scalar(currentOwner, node);
                types.put(node, info);
                return info;
            }

            issues.add(new SemanticIssue(
                    "15.3",
                    "error",
                    "self used outside member function",
                    idNode.line,
                    idNode.col
            ));
            TypeInfo err = TypeInfo.error(node);
            types.put(node, err);
            return err;
        }

        SymTabEntry entry = ownerClass == null
                ? lookupVariableInCurrentContext(idNode.value)
                : (classHasInheritanceCycle(ownerClass)
                    ? lookupDirectMemberVariable(ownerClass, idNode.value)
                    : lookupMemberVariable(ownerClass, idNode.value));

        if (entry == null) {
            if (ownerClass == null && qualifiedAssignmentLhs) {
                TypeInfo err = TypeInfo.error(node);
                types.put(node, err);
                return err;
            }

            if (ownerClass == null && isWithinReturnStatement(node)) {
                TypeInfo err = TypeInfo.error(node);
                types.put(node, err);
                return err;
            }

            String msg = ownerClass == null
                    ? "Undeclared local variable: " + idNode.value
                    : "Undeclared member variable: " + idNode.value;
            String code = ownerClass == null ? "11.1" : "11.2";

            issues.add(new SemanticIssue(code, "error", msg, idNode.line, idNode.col));
            TypeInfo err = TypeInfo.error(node);
            types.put(node, err);
            return err;
        }

        TypeInfo info = applyIndices(entry, indexList, idNode);
        info.entry = entry;
        types.put(node, info);
        return info;
    }



    private boolean isWithinQualifiedAssignmentLhs(ASTNode node) {
        if (node == null || node.parent == null) return false;
        ASTNode assign = node.parent;
        if (!"assignStat".equals(assign.kind)) return false;
        if (child(assign, 0) != node) return false;
        ASTNode dot = assign.parent;
        return dot != null
                && "dot".equals(dot.kind)
                && dot.children.size() > 1
                && dot.children.get(1) == assign;
    }

    private boolean isWithinReturnStatement(ASTNode node) {
        ASTNode cur = node;
        while (cur != null) {
            if ("returnStat".equals(cur.kind)) return true;
            if ("funcDef".equals(cur.kind) || "prog".equals(cur.kind)) return false;
            cur = cur.parent;
        }
        return false;
    }

    private String ownerClassFromQualifiedAssignmentLhs(ASTNode node) {
        if (node == null || node.parent == null) return null;
        ASTNode assign = node.parent;
        if (!"assignStat".equals(assign.kind)) return null;
        if (child(assign, 0) != node) return null;
        ASTNode dot = assign.parent;
        if (dot == null || !"dot".equals(dot.kind)) return null;
        if (dot.children.size() < 2 || dot.children.get(1) != assign) return null;

        TypeInfo owner = typeOf(child(dot, 0));
        if (owner == null || owner.error || !owner.isClassScalar()) return null;
        return owner.baseType;
    }


    private boolean classHasInheritanceCycle(String className) {
        SymTabEntry cls = classes.get(canonicalName(className));
        return cls != null && hasInheritanceCycle(cls.link, new HashSet<>(), new HashSet<>());
    }

    private boolean hasInheritanceCycle(SymTab table, Set<SymTab> active, Set<SymTab> done) {
        if (table == null) return false;
        if (active.contains(table)) return true;
        if (done.contains(table)) return false;
        active.add(table);
        for (SymTab inherited : table.inheritedTables) {
            if (hasInheritanceCycle(inherited, active, done)) return true;
        }
        active.remove(table);
        done.add(table);
        return false;
    }

    private SymTabEntry lookupDirectMemberVariable(String className, String name) {
        SymTabEntry cls = classes.get(canonicalName(className));
        if (cls == null || cls.link == null) return null;
        for (SymTabEntry e : cls.link.entries) {
            if (e.kind == SemTabEntryKind.VARIABLE && e.name.equalsIgnoreCase(name)) {
                return e;
            }
        }
        return null;
    }

    private TypeInfo resolveFunctionCallNode(ASTNode node, String ownerClass) {
        ASTNode idNode = child(node, 0);
        ASTNode aParams = child(node, 1);

        if (idNode == null || idNode.value == null) {
            TypeInfo err = TypeInfo.error(node);
            types.put(node, err);
            return err;
        }

        List<TypeInfo> argInfos = new ArrayList<>();
        if (aParams != null) {
            for (ASTNode arg : aParams.children) {
                argInfos.add(typeOf(arg));
            }
        }

        if (argInfos.stream().anyMatch(t -> t.error)) {
            TypeInfo err = TypeInfo.error(node);
            types.put(node, err);
            return err;
        }

        List<SymTabEntry> candidates = ownerClass == null
                ? lookupCallableInCurrentContext(idNode.value)
                : lookupMemberFunctions(ownerClass, idNode.value);

        if (candidates.isEmpty()) {
            if (ownerClass == null) {
                if (currentOwnerClass() != null) {
                    List<SymTabEntry> memberCandidates = lookupMemberFunctions(currentOwnerClass(), idNode.value);
                    if (!memberCandidates.isEmpty()) {
                        candidates = memberCandidates;
                    }
                }

                if (candidates.isEmpty()) {
                    issues.add(new SemanticIssue(
                            "11.4",
                            "error",
                            "Undeclared/undefined free function: " + idNode.value,
                            idNode.line,
                            idNode.col
                    ));
                    TypeInfo err = TypeInfo.error(node);
                    types.put(node, err);
                    return err;
                }
            } else {
                if (!isFunctionDefinitionHeaderReference(node, ownerClass, idNode.value)) {
                    issues.add(new SemanticIssue(
                            "11.3",
                            "error",
                            "Undeclared member function: " + idNode.value,
                            idNode.line,
                            idNode.col
                    ));
                }
                TypeInfo err = TypeInfo.error(node);
                types.put(node, err);
                return err;
            }
        }

        SymTabEntry matched = matchFunction(candidates, argInfos, idNode, ownerClass != null);
        if (matched == null) {
            TypeInfo err = TypeInfo.error(node);
            types.put(node, err);
            return err;
        }

        TypeInfo info = TypeInfo.scalar(matched.type, node);
        info.entry = matched;
        types.put(node, info);
        return info;
    }


    private boolean isFunctionDefinitionHeaderReference(ASTNode node, String ownerClass, String functionName) {
        if (ownerClass == null || functionName == null || node == null) return false;

        ASTNode cur = node;
        while (cur != null) {
            if ("funcHead".equals(cur.kind)) {
                ASTNode ownerNode = child(cur, 0);
                ASTNode nameNode = child(cur, 1);
                return ownerNode != null
                        && nameNode != null
                        && ownerClass.equals(ownerNode.value)
                        && functionName.equals(nameNode.value);
            }
            if ("funcDef".equals(cur.kind) || "prog".equals(cur.kind)) break;
            cur = cur.parent;
        }
        return false;
    }

    private TypeInfo resolveChainNode(ASTNode node, String ownerClass) {
        if (node == null) return TypeInfo.error(null);

        return switch (node.kind) {
            case "variable" -> resolveVariableNode(node, ownerClass);
            case "functionCall" -> resolveFunctionCallNode(node, ownerClass);
            case "dot" -> {
                ASTNode left = child(node, 0);
                TypeInfo first = resolveChainNode(left, ownerClass);

                if (first.error) {
                    TypeInfo err = TypeInfo.error(node);
                    types.put(node, err);
                    yield err;
                }

                if (!first.isClassScalar() || !classes.containsKey(canonicalName(first.baseType))) {
                    issues.add(new SemanticIssue(
                            "15.1",
                            "error",
                            "\".\" operator used on non-class type",
                            bestLine(left != null ? left : node),
                            bestCol(left != null ? left : node)
                    ));
                    TypeInfo err = TypeInfo.error(node);
                    types.put(node, err);
                    yield err;
                }

                TypeInfo second = resolveChainNode(child(node, 1), first.baseType);
                types.put(node, second);
                yield second;
            }
            default -> typeOf(node);
        };
    }

    private TypeInfo applyIndices(SymTabEntry entry, ASTNode indexList, ASTNode blame) {
        List<Integer> remaining = new ArrayList<>(entry.dimensions == null ? Collections.emptyList() : entry.dimensions);
        int declaredDims = remaining.size();
        int used = 0;

        if (indexList != null) {
            for (ASTNode idx : indexList.children) {
                ASTNode idxExpr = child(idx, 0);
                TypeInfo idxType = typeOf(idxExpr);
                if (idxType.error) continue;

                if (!idxType.isScalar() || !"integer".equals(idxType.baseType)) {
                    issues.add(new SemanticIssue(
                            "13.2",
                            "error",
                            "Array index is not an integer",
                            bestLine(idxExpr != null ? idxExpr : idx),
                            bestCol(idxExpr != null ? idxExpr : idx)
                    ));
                }
                used++;
            }
        }

        if (used > declaredDims) {
            issues.add(new SemanticIssue(
                    "13.1",
                    "error",
                    "Use of array with wrong number of dimensions",
                    blame.line,
                    blame.col
            ));
            return TypeInfo.error(blame);
        }

        for (int i = 0; i < used; i++) {
            remaining.remove(0);
        }

        if (declaredDims > 0 && used < declaredDims && !isWithinArgumentList(blame)) {
            issues.add(new SemanticIssue(
                    "13.1",
                    "error",
                    "Use of array with wrong number of dimensions",
                    blame.line,
                    blame.col
            ));
            return TypeInfo.error(blame);
        }

        TypeInfo info = new TypeInfo(entry.type, remaining, blame);
        info.entry = entry;
        return info;
    }

    private SymTabEntry matchFunction(List<SymTabEntry> candidates, List<TypeInfo> args, ASTNode blame, boolean memberCall) {
        boolean sawSameArity = false;
        boolean sawArrayDimMismatch = false;

        for (SymTabEntry c : candidates) {
            if (c.paramTypes.size() != args.size()) continue;

            sawSameArity = true;
            boolean ok = true;
            boolean candidateArrayDimMismatch = false;

            for (int i = 0; i < args.size(); i++) {
                TypeInfo expected = parseTypeSpec(c.paramTypes.get(i), blame);
                TypeInfo actual = args.get(i);

                if (!isAssignable(expected, actual)) {
                    ok = false;

                    if (Objects.equals(expected.baseType, actual.baseType)
                            && expected.dimensions.size() != actual.dimensions.size()) {
                        candidateArrayDimMismatch = true;
                    } else if (Objects.equals(expected.baseType, actual.baseType)
                            && expected.dimensions.size() == actual.dimensions.size()
                            && expected.dimensions.size() > 0) {
                        for (int d = 0; d < expected.dimensions.size(); d++) {
                            int ed = expected.dimensions.get(d);
                            int ad = actual.dimensions.get(d);
                            if (ed >= 0 && ad >= 0 && ed != ad) {
                                candidateArrayDimMismatch = true;
                                break;
                            }
                        }
                    }

                    if (!candidateArrayDimMismatch) {
                        break;
                    }
                }
            }

            if (ok) return c;
            if (candidateArrayDimMismatch) sawArrayDimMismatch = true;
        }

        if (!candidates.isEmpty()) {
            if (!sawSameArity) {
                issues.add(new SemanticIssue(
                        "12.1",
                        "error",
                        "Function call with wrong number of parameters",
                        bestLine(blame),
                        bestCol(blame)
                ));
            } else if (sawArrayDimMismatch) {
                issues.add(new SemanticIssue(
                        "13.3",
                        "error",
                        "Array parameter using wrong number of dimensions",
                        bestLine(blame),
                        bestCol(blame)
                ));
            } else {
                issues.add(new SemanticIssue(
                        "12.2",
                        "error",
                        "Function call with wrong type of parameters",
                        bestLine(blame),
                        bestCol(blame)
                ));
            }
        }

        return null;
    }

    private List<SymTabEntry> lookupCallableInCurrentContext(String name) {
        List<SymTabEntry> out = new ArrayList<>();

        String owner = currentOwnerClass();
        if (owner != null) {
            out.addAll(lookupMemberFunctions(owner, name));
        }

        if (globalTable != null) {
            for (SymTabEntry e : globalTable.entries) {
                if (e != null
                        && e.kind == SemTabEntryKind.FUNCTION
                        && e.name != null
                        && e.name.equalsIgnoreCase(name)) {
                    out.add(e);
                }
            }
        }

        return out;
    }

    private SymTabEntry lookupVariableInCurrentContext(String name) {
        FunctionContext ctx = functionStack.peek();

        if (ctx != null && ctx.localTable != null) {
            for (SymTabEntry e : ctx.localTable.entries) {
                if ((e.kind == SemTabEntryKind.VARIABLE || e.kind == SemTabEntryKind.PARAMETER)
                        && e.name.equalsIgnoreCase(name)) {
                    if (!isBuiltinType(e.type) && !classes.containsKey(canonicalName(e.type))) {
                        continue;
                    }
                    return e;
                }
            }
        }

        String owner = currentOwnerClass();
        if (owner != null) {
            SymTabEntry member = lookupMemberVariable(owner, name);
            if (member != null) return member;
        }

        return null;
    }

    private SymTabEntry lookupMemberVariable(String className, String name) {
        SymTabEntry cls = classes.get(canonicalName(className));
        if (cls == null || cls.link == null) return null;
        return lookupMemberVariableRecursive(cls.link, name, new HashSet<>());
    }

    private SymTabEntry lookupMemberVariableRecursive(SymTab table, String name, Set<SymTab> seen) {
        if (table == null || !seen.add(table)) return null;

        for (SymTabEntry e : table.entries) {
            if (e.kind == SemTabEntryKind.VARIABLE
                    && e.name.equalsIgnoreCase(name)) {
                return e;
            }
        }

        for (SymTab inherited : table.inheritedTables) {
            SymTabEntry found = lookupMemberVariableRecursive(inherited, name, seen);
            if (found != null) return found;
        }

        return null;
    }

    private List<SymTabEntry> lookupMemberFunctions(String className, String name) {
        SymTabEntry cls = classes.get(canonicalName(className));
        if (cls == null || cls.link == null) return Collections.emptyList();

        List<SymTabEntry> out = new ArrayList<>();
        collectMemberFunctions(cls.link, name, out, new HashSet<>());
        return out;
    }

    private void collectMemberFunctions(SymTab table, String name, List<SymTabEntry> out, Set<SymTab> seen) {
        if (table == null || !seen.add(table)) return;

        for (SymTabEntry e : table.entries) {
            if (e.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL && e.name.equalsIgnoreCase(name)) {
                out.add(e);
            }
        }

        for (SymTab inherited : table.inheritedTables) {
            collectMemberFunctions(inherited, name, out, seen);
        }
    }

    private SymTabEntry findProgramEntry() {
        if (globalTable == null) return null;

        for (SymTabEntry e : globalTable.entries) {
            if (e.kind == SemTabEntryKind.PROGRAM) return e;
        }

        return null;
    }

    private String currentOwnerClass() {
        FunctionContext ctx = functionStack.peek();
        return ctx == null ? null : ctx.ownerClass;
    }

    private TypeInfo parseTypeSpec(String spec, ASTNode blame) {
        if (spec == null || spec.isEmpty()) return TypeInfo.error(blame);

        String base = spec;
        List<Integer> dims = new ArrayList<>();
        int idx = spec.indexOf('[');

        if (idx >= 0) {
            base = spec.substring(0, idx);
            int i = idx;
            while (i < spec.length()) {
                int l = spec.indexOf('[', i);
                if (l < 0) break;
                int r = spec.indexOf(']', l);
                if (r < 0) break;

                String inside = spec.substring(l + 1, r);
                dims.add(inside.isEmpty() ? -1 : Integer.parseInt(inside));
                i = r + 1;
            }
        }

        return new TypeInfo(canonicalName(base), dims, blame);
    }

    private boolean sameType(TypeInfo a, TypeInfo b) {
        if (a == null || b == null) return false;
        if (a.error || b.error) return false;
        if (!Objects.equals(canonicalName(a.baseType), canonicalName(b.baseType))) return false;
        if (a.dimensions.size() != b.dimensions.size()) return false;

        for (int i = 0; i < a.dimensions.size(); i++) {
            int da = a.dimensions.get(i);
            int db = b.dimensions.get(i);
            if (da >= 0 && db >= 0 && da != db) return false;
        }

        return true;
    }

    private boolean isAssignable(TypeInfo expected, TypeInfo actual) {
        if (expected == null || actual == null) return false;
        if (expected.error || actual.error) return false;
        if (sameType(expected, actual)) return true;
        return expected.dimensions.isEmpty()
                && actual.dimensions.isEmpty()
                && "float".equals(canonicalName(expected.baseType))
                && "integer".equals(canonicalName(actual.baseType));
    }

    private boolean sameNumericScalarType(TypeInfo a, TypeInfo b) {
        if (a == null || b == null) return false;
        if (a.error || b.error) return false;
        if (!a.isScalar() || !b.isScalar()) return false;

        String ta = canonicalName(a.baseType);
        String tb = canonicalName(b.baseType);
        if (!("integer".equals(ta) || "float".equals(ta))) return false;
        if (!("integer".equals(tb) || "float".equals(tb))) return false;

        return Objects.equals(ta, tb);
    }

    private boolean isBuiltinType(String s) {
        String n = canonicalName(s);
        return "integer".equals(n) || "float".equals(n) || "void".equals(n);
    }

    private TypeInfo typeOf(ASTNode node) {
        if (node == null) return TypeInfo.error(null);

        TypeInfo existing = types.get(node);
        if (existing != null) return existing;

        return switch (node.kind) {
            case "variable" -> {
                if (isRightOfDot(node)) yield TypeInfo.error(node);
                yield resolveVariableNode(node, null);
            }
            case "functionCall" -> {
                if (isRightOfDot(node)) yield TypeInfo.error(node);
                yield resolveFunctionCallNode(node, null);
            }
            case "dot" -> resolveDotNode(node);
            case "intnum" -> TypeInfo.scalar("integer", node);
            case "floatnum" -> TypeInfo.scalar("float", node);
            case "factor", "expr", "statement", "writeStat", "readStat", "returnStat" -> typeOf(child(node, 0));
            default -> TypeInfo.error(node);
        };
    }

    private boolean isRightOfDot(ASTNode node) {
        return node != null
                && node.parent != null
                && "dot".equals(node.parent.kind)
                && node.parent.children.size() > 1
                && node.parent.children.get(1) == node;
    }

    private boolean isWithinArgumentList(ASTNode node) {
        ASTNode cur = node;
        while (cur != null) {
            if ("aParams".equals(cur.kind)) return true;

            if ("funcDef".equals(cur.kind)
                    || "assignStat".equals(cur.kind)
                    || "returnStat".equals(cur.kind)
                    || "readStat".equals(cur.kind)
                    || "writeStat".equals(cur.kind)
                    || "prog".equals(cur.kind)) {
                return false;
            }

            cur = cur.parent;
        }
        return false;
    }

    private ASTNode child(ASTNode node, int index) {
        if (node == null || index < 0 || index >= node.children.size()) return null;
        return node.children.get(index);
    }

    private void consumeChild(ASTNode node, int index) {
        typeOf(child(node, index));
    }

    private int bestLine(ASTNode node) {
        ASTNode src = findBestSourceNode(node);
        return src != null ? src.line : -1;
    }

    private int bestCol(ASTNode node) {
        ASTNode src = findBestSourceNode(node);
        return src != null ? src.col : -1;
    }

    private ASTNode findBestSourceNode(ASTNode node) {
        if (node == null) return null;
        if (node.line > 0) return node;

        for (ASTNode child : node.children) {
            ASTNode found = findBestSourceNode(child);
            if (found != null) return found;
        }

        return null;
    }

    private static final class FunctionContext {
        final SymTabEntry function;
        final SymTab localTable;
        final String ownerClass;

        FunctionContext(SymTabEntry function, SymTab localTable, String ownerClass) {
            this.function = function;
            this.localTable = localTable;
            this.ownerClass = ownerClass;
        }
    }

    private static final class TypeInfo {
        final String baseType;
        final List<Integer> dimensions;
        final boolean error;
        SymTabEntry entry;

        TypeInfo(String baseType, List<Integer> dimensions, ASTNode node) {
            this.baseType = baseType;
            this.dimensions = dimensions == null ? new ArrayList<>() : new ArrayList<>(dimensions);
            this.error = false;
        }

        TypeInfo(boolean error) {
            this.baseType = "typeerror";
            this.dimensions = new ArrayList<>();
            this.error = error;
        }

        static TypeInfo scalar(String baseType, ASTNode node) {
            return new TypeInfo(baseType, Collections.emptyList(), node);
        }

        static TypeInfo error(ASTNode node) {
            return new TypeInfo(true);
        }

        boolean isScalar() {
            return !error && dimensions.isEmpty();
        }

        boolean isClassScalar() {
            return isScalar()
                    && !"integer".equals(baseType)
                    && !"float".equals(baseType)
                    && !"void".equals(baseType);
        }

        int dimCount() {
            return dimensions.size();
        }
    }
}