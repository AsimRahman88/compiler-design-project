import java.util.*;


public class CodeGenerationVisitor extends Visitor {


    private final StringBuilder codeSection = new StringBuilder();
    private final StringBuilder dataSection = new StringBuilder();


    private final SymTab globalTable;


    private final Map<String, Integer> classSizeCache = new LinkedHashMap<>();

    private final Map<String, Integer> memberOffsetCache = new LinkedHashMap<>();

    private final Map<SymTab, Integer> frameSizeCache = new IdentityHashMap<>();

    private static final int MAX_TEMPS = 16;

    private int labelCounter = 0;
    private int tempIdx      = 0;

    private final Map<String, Integer> retbufSizes = new LinkedHashMap<>();


    private String      currentFuncLabel     = null;
    private SymTab      currentFuncTable     = null;
    private String      currentOwnerClass    = null;
    private int         currentBaseFrameSize = 0;
    private int         currentFrameSize     = 0;
    private SymTabEntry currentFuncEntry     = null;
    private boolean     isMemberFunc         = false;

    public CodeGenerationVisitor(SymTab globalTable) {
        this.globalTable = globalTable;
    }

    public String getMoonCode() {
        StringBuilder sb = new StringBuilder();
        sb.append(codeSection);
        sb.append("\n% ====== data section ======\n");
        sb.append(dataSection);
        sb.append("\n% ====== newlib ======\n");
        sb.append(newlibCode());
        return sb.toString();
    }

    @Override public void enter(ASTNode node) { }

    @Override
    public void exit(ASTNode node) {
        if ("prog".equals(node.kind)) genProg(node);
    }

    private void computeAllClassSizes() {
        if (globalTable == null) return;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (SymTabEntry e : globalTable.entries) {
                if (e.kind != SemTabEntryKind.CLASS || e.link == null) continue;
                String key = e.name.toLowerCase();
                if (classSizeCache.containsKey(key)) continue;
                int sz = computeOneClassSize(e.link, e.name);
                if (sz >= 0) {
                    classSizeCache.put(key, sz);
                    changed = true;
                }
            }
        }
    }

    private int computeOneClassSize(SymTab classTable, String className) {
        int offset = 0;

        for (SymTab inherited : classTable.inheritedTables) {
            for (SymTabEntry m : inherited.entries) {
                if (m.kind != SemTabEntryKind.VARIABLE) continue;
                int sz = rawTypeSize(m.type, m.dimensions);
                if (sz < 0) return -1;
                String key = className.toLowerCase() + ":" + m.name.toLowerCase();
                memberOffsetCache.put(key, offset);
                m.memOffset = offset;
                m.memSize   = sz;
                offset += sz;
            }
        }

        for (SymTabEntry m : classTable.entries) {
            if (m.kind != SemTabEntryKind.VARIABLE) continue;
            int sz = rawTypeSize(m.type, m.dimensions);
            if (sz < 0) return -1;
            String key = className.toLowerCase() + ":" + m.name.toLowerCase();
            memberOffsetCache.put(key, offset);
            m.memOffset = offset;
            m.memSize   = sz;
            offset += sz;
        }
        return offset;
    }


    private int computeFrameSize(SymTab table, boolean memberFunction) {
        int offset = -4;
        if (memberFunction) offset -= 4;

        for (SymTabEntry e : table.entries) {
            if (e.kind != SemTabEntryKind.PARAMETER) continue;
            int sz = isRefParam(e) ? 4 : rawTypeSize(e.type, e.dimensions);
            if (sz <= 0) sz = 4;
            e.memSize   = sz;
            offset     -= sz;
            e.memOffset = offset;
        }
        for (SymTabEntry e : table.entries) {
            if (e.kind != SemTabEntryKind.VARIABLE) continue;
            int sz = rawTypeSize(e.type, e.dimensions);
            if (sz <= 0) sz = 4;
            e.memSize   = sz;
            offset     -= sz;
            e.memOffset = offset;
        }
        return -offset;
    }

    private void genProg(ASTNode prog) {
        ASTNode classList    = child(prog, 0);
        ASTNode funcDefList  = child(prog, 1);
        ASTNode mainBody     = child(prog, 2);

        computeAllClassSizes();

        if (funcDefList != null) {
            for (ASTNode fd : funcDefList.children) {
                if (fd == null || fd.symtabentry == null || fd.symtabentry.link == null) continue;
                boolean mem = fd.symtabentry.ownerClass != null;
                int fs = computeFrameSize(fd.symtabentry.link, mem);
                frameSizeCache.put(fd.symtabentry.link, fs);
            }
        }
        SymTabEntry mainEntry = findProgramEntry();
        if (mainEntry != null && mainEntry.link != null) {
            int fs = computeFrameSize(mainEntry.link, false);
            frameSizeCache.put(mainEntry.link, fs);
        }

        emitCode("",       "entry", "",                   "program entry point");
        emitCode("",       "addi",  "r14,r0,topaddr",     "initialize stack pointer");

        int mainBaseFS = (mainEntry != null && mainEntry.link != null)
                         ? frameSizeCache.getOrDefault(mainEntry.link, 0) : 0;
        int mainFS = mainBaseFS + MAX_TEMPS * 4;
        if (mainFS > 0)
            emitCode("", "subi", "r14,r14," + mainFS, "allocate main frame");
        emitCode("", "sw", "-4(r14),r15", "save link in main");

        currentFuncLabel     = "main";
        currentFuncTable     = mainEntry != null ? mainEntry.link : null;
        currentOwnerClass    = null;
        currentBaseFrameSize = mainBaseFS;
        currentFrameSize     = mainFS;
        currentFuncEntry     = mainEntry;
        isMemberFunc         = false;

        emitCode("", "", "", "====== main body ======");
        if (mainBody != null) {
            ASTNode statList = child(mainBody, 1);
            if (statList != null) genStatementList(statList);
        }

        emitCode("", "lw",   "r15,-4(r14)", "restore main link");
        if (mainFS > 0)
            emitCode("", "addi", "r14,r14," + mainFS, "deallocate main frame");
        emitCode("", "hlt", "", "program end");

        if (funcDefList != null)
            for (ASTNode fd : funcDefList.children)
                if (fd != null) genFuncDef(fd);

        emitDataSection();
    }

    private void genFuncDef(ASTNode funcDef) {
        SymTabEntry entry = funcDef.symtabentry;
        if (entry == null || entry.link == null) return;

        String      savLabel   = currentFuncLabel;
        SymTab      savTable   = currentFuncTable;
        String      savOwner   = currentOwnerClass;
        int         savBaseFS  = currentBaseFrameSize;
        int         savFS      = currentFrameSize;
        SymTabEntry savEntry   = currentFuncEntry;
        boolean     savMem     = isMemberFunc;

        boolean mem    = entry.ownerClass != null;
        String  label  = funcLabel(entry);
        int     baseFS = frameSizeCache.getOrDefault(entry.link, 0);

        currentFuncLabel     = label;
        currentFuncTable     = entry.link;
        currentOwnerClass    = entry.ownerClass;
        currentBaseFrameSize = baseFS;
        currentFrameSize     = baseFS + MAX_TEMPS * 4;
        currentFuncEntry     = entry;
        isMemberFunc         = mem;

        emitCode("", "", "", "====== " + label + " (" + (mem ? entry.ownerClass + "::" : "") + entry.name + ") ======");
        emitCode(label, "sw", "-4(r14),r15", "save link");

        ASTNode body = child(funcDef, 1);
        if (body != null) {
            ASTNode statList = child(body, 1);
            if (statList != null) genStatementList(statList);
        }

        if ("void".equalsIgnoreCase(entry.type) || entry.type == null) {
            emitCode("", "lw",  "r15,-4(r14)", "restore link");
            emitCode("", "jr",  "r15",          "return from " + label);
        }

        currentFuncLabel     = savLabel;
        currentFuncTable     = savTable;
        currentOwnerClass    = savOwner;
        currentBaseFrameSize = savBaseFS;
        currentFrameSize     = savFS;
        currentFuncEntry     = savEntry;
        isMemberFunc         = savMem;
    }

    private void genStatementList(ASTNode list) {
        if (list == null) return;
        for (ASTNode s : list.children) if (s != null) genStatement(s);
    }

    private void genStatement(ASTNode stat) {
        if (stat == null) return;
        tempIdx = 0;
        emitCode("", "", "", "-- " + stat.kind + " --");
        switch (stat.kind) {
            case "assignStat"   -> genAssignStat(stat);
            case "ifStat"       -> genIfStat(stat);
            case "whileStat"    -> genWhileStat(stat);
            case "readStat"     -> genReadStat(stat);
            case "writeStat"    -> genWriteStat(stat);
            case "returnStat"   -> genReturnStat(stat);
            case "dot"          -> genDotStat(stat);
            case "statBlock"    -> genStatBlock(stat);
            case "statementList"-> genStatementList(stat);
            case "functionCall" -> { genFreeCall(stat); }
            default             -> { /* skip */ }
        }
    }

    private void genStatBlock(ASTNode sb) {
        if (sb == null) return;
        ASTNode inner = child(sb, 0);
        if (inner != null) genStatementList(inner);
    }

    private void genAssignStat(ASTNode assign) {
        ASTNode lhs = child(assign, 0);
        ASTNode rhs = child(assign, 2);

        if (rhs != null && isObjectCall(rhs)) {
            genObjectCallAndAssign(lhs, rhs);
            return;
        }

        genExpr(rhs);
        if (isFloatExpr(lhs) && !isFloatExpr(rhs))
            emitCode("", "muli", "r1,r1,1000", "int→float scale for assignment");
        emitCode("", "add", "r3,r0,r1", "save rhs in r3");
        genLValueAddr(lhs);
        emitCode("", "sw", "0(r11),r3", "assignStat: store result");
    }

    private void genIfStat(ASTNode n) {
        String elseL = newLabel("else");
        String endL  = newLabel("endif");

        genExpr(child(n, 0));
        emitCode("", "bz",  "r1," + elseL,  "branch to else");
        genStatBlock(child(n, 1));
        emitCode("", "j",   endL,            "jump past else");
        emitCode(elseL, "", "", "else");
        genStatBlock(child(n, 2));
        emitCode(endL,  "", "", "endif");
    }

    private void genWhileStat(ASTNode n) {
        String loopL = newLabel("while");
        String endL  = newLabel("endwhile");

        emitCode(loopL, "", "", "while start");
        genExpr(child(n, 0));
        emitCode("", "bz", "r1," + endL, "exit while");
        genStatBlock(child(n, 1));
        emitCode("", "j", loopL, "loop back");
        emitCode(endL, "", "", "endwhile");
    }

    private void genReadStat(ASTNode n) {
        ASTNode target = child(n, 0);
        String  type   = getVarType(target);
        boolean isFloat = "float".equalsIgnoreCase(type);
        emitCode("", "addi", "r1,r0,63",           "prompt char '?'");
        emitCode("", "putc", "r1",                  "print prompt");
        if (isFloat) {
            emitCode("", "jl", "r15,getfloat", "read float (integer repr) from stdin");
        } else {
            emitCode("", "jl", "r15,getint",   "read integer from stdin");
        }
        emitCode("", "add", "r3,r0,r1", "save read value in r3");
        genLValueAddr(target);
        emitCode("", "sw", "0(r11),r3", "store read value");
    }

    private void genWriteStat(ASTNode n) {
        ASTNode expr = child(n, 0);
        genExpr(expr);
        if (isFloatExpr(expr)) {
            emitCode("", "jl",   "r15,putfloat", "write float to stdout");
        } else {
            emitCode("", "jl",   "r15,putint",   "write integer to stdout");
        }
        emitCode("", "addi", "r1,r0,10", "newline char");
        emitCode("", "putc", "r1",        "print newline");
    }

    private void genReturnStat(ASTNode n) {
        ASTNode expr = child(n, 0);
        String retType = currentFuncEntry != null ? currentFuncEntry.type : null;
        boolean primitiveRet = retType == null || isBuiltinType(retType);

        if (primitiveRet) {
            genExpr(expr);
            emitCode("", "add", "r13,r0,r1", "return value → r13");
        } else {
            int retSize = classSizeCache.getOrDefault(retType.toLowerCase(), 4);
            String rbLabel = "rb_" + currentFuncLabel;
            retbufSizes.put(currentFuncLabel, retSize);

            genObjectAddr(expr);
            emitCode("", "addi", "r12,r0," + rbLabel, "r12 = retbuf addr");
            copyWords("r11", "r12", retSize);
            emitCode("", "addi", "r13,r0," + rbLabel, "r13 = retbuf addr");
        }
        emitCode("", "lw", "r15,-4(r14)", "restore link");
        emitCode("", "jr", "r15",          "return from " + currentFuncLabel);
    }

    private void genDotStat(ASTNode dot) {
        ASTNode left  = child(dot, 0);
        ASTNode right = child(dot, 1);

        if (right == null) return;

        if ("assignStat".equals(right.kind)) {
            ASTNode memberVar = child(right, 0);
            ASTNode rhs       = child(right, 2);
            ASTNode idxList   = child(memberVar, 1);

            if (rhs != null && isObjectCall(rhs)) {
                genObjectCallAndAssignMember(left, memberVar, rhs);
                return;
            }

            genExpr(rhs);
            String className  = getVarType(left);
            String memberName = getMemberName(memberVar);
            SymTabEntry memberEntry2 = findMember(className, memberName);
            if (memberEntry2 != null && "float".equalsIgnoreCase(memberEntry2.type)
                    && !isFloatExpr(rhs))
                emitCode("", "muli", "r1,r1,1000", "int→float scale for " + memberName);
            emitCode("", "add", "r2,r0,r1", "save rhs in r2");

            genObjectBaseAddr(left);
            int    mOff       = memberOff(className, memberName);
            emitCode("", "addi", "r11,r11," + mOff, "offset to " + memberName);

            if (idxList != null && !idxList.children.isEmpty()) {
                SymTabEntry memberEntry = findMember(className, memberName);
                if (memberEntry != null)
                    genArrayElemAddrFromBase(memberEntry, idxList, "r11");
            }

            emitCode("", "sw", "0(r11),r2", "store to " + className + "." + memberName);

        } else if ("dot".equals(right.kind)) {
            genChainedDotStat(dot);
        }
    }

    private void genChainedDotStat(ASTNode dot) {
        ASTNode terminal = findTerminalAssignStat(dot);
        if (terminal == null) return;
        ASTNode rhs = child(terminal, 2);
        genExpr(rhs);
        String termType = getChainedTerminalMemberType(dot);
        if ("float".equalsIgnoreCase(termType) && !isFloatExpr(rhs))
            emitCode("", "muli", "r1,r1,1000", "int→float scale for chained member");
        emitCode("", "add", "r2,r0,r1", "save rhs");
        genDotLValueAddr(dot);
        emitCode("", "sw", "0(r11),r2", "chained dot store");
    }

    private ASTNode findTerminalAssignStat(ASTNode node) {
        if (node == null) return null;
        if ("assignStat".equals(node.kind)) return node;
        for (ASTNode c : node.children) {
            ASTNode found = findTerminalAssignStat(c);
            if (found != null) return found;
        }
        return null;
    }

    private void genExpr(ASTNode expr) {
        if (expr == null) { emitCode("", "addi", "r1,r0,0", "null expr"); return; }
        switch (expr.kind) {
            case "intnum"       -> genIntLit(expr);
            case "floatnum"     -> genFloatLit(expr);
            case "variable"     -> genVariableLoad(expr);
            case "functionCall" -> { genFreeCall(expr); emitCode("", "add","r1,r0,r13","move retval to r1"); }
            case "dot"          -> genDotExpr(expr);
            case "addOp"        -> genBinOp(expr);
            case "multOp"       -> genBinOp(expr);
            case "relExpr"      -> genRelExpr(expr);
            case "factor"       -> genFactor(expr);
            default -> {
                if (expr.children.size() == 1) genExpr(child(expr, 0));
                else emitCode("", "addi", "r1,r0,0", "unknown expr: " + expr.kind);
            }
        }
    }

    private void genIntLit(ASTNode n) {
        int v = 0;
        try { v = Integer.parseInt(n.value); } catch (Exception ignored) {}
        emitCode("", "addi", "r1,r0," + v, "int literal " + n.value);
    }

    private void genFloatLit(ASTNode n) {
        double v = 0;
        try { v = Double.parseDouble(n.value); } catch (Exception ignored) {}
        boolean neg  = v < 0;
        double  absV = Math.abs(v);
        int intPart  = (int) absV;
        int fracPart = (int) Math.round((absV - intPart) * 1000);
        emitCode("", "addi", "r1,r0," + intPart,  "float " + n.value + " int part");
        emitCode("", "muli", "r1,r1,1000",          "scale *1000");
        if (fracPart != 0)
            emitCode("", "addi", "r1,r1," + fracPart, "float " + n.value + " frac part");
        if (neg)
            emitCode("", "sub",  "r1,r0,r1",           "negate float " + n.value);
    }

    private void genBinOp(ASTNode n) {
        int t = allocTemp();
        genExpr(child(n, 0));
        emitCode("", "sw", tempAddr(t) + ",r1", "save left operand");
        genExpr(child(n, 1));
        emitCode("", "lw", "r2," + tempAddr(t), "restore left operand");
        freeTemp();
        boolean leftFloat  = isFloatExpr(child(n, 0));
        boolean rightFloat = isFloatExpr(child(n, 1));
        switch (n.value == null ? "" : n.value) {
            case "+"   -> {
                if (leftFloat && !rightFloat)
                    emitCode("","muli","r1,r1,1000","int→float scale rhs for +");
                else if (!leftFloat && rightFloat)
                    emitCode("","muli","r2,r2,1000","int→float scale lhs for +");
                emitCode("","add","r1,r2,r1","add");
            }
            case "-"   -> {
                if (leftFloat && !rightFloat)
                    emitCode("","muli","r1,r1,1000","int→float scale rhs for -");
                else if (!leftFloat && rightFloat)
                    emitCode("","muli","r2,r2,1000","int→float scale lhs for -");
                emitCode("","sub","r1,r2,r1","sub");
            }
            case "*"   -> {
                emitCode("","mul","r1,r2,r1","mul");
                if (leftFloat && rightFloat)
                    emitCode("","divi","r1,r1,1000","float mul: descale");
            }
            case "/"   -> {
                if (leftFloat && rightFloat) {
                    emitCode("","muli","r2,r2,1000","float div: prescale");
                    emitCode("","div","r1,r2,r1","div");
                } else if (!leftFloat && rightFloat) {
                    emitCode("","muli","r2,r2,1000","int/float div: scale int *1000");
                    emitCode("","add", "r3,r0,r2", "int/float div: save scaled int");
                    emitCode("","div", "r3,r3,r1", "int/float div: q1 = scaled/divisor");
                    emitCode("","mod", "r2,r2,r1", "int/float div: remainder");
                    emitCode("","muli","r2,r2,1000","int/float div: scale remainder *1000");
                    emitCode("","div", "r2,r2,r1", "int/float div: q2 = rem/divisor");
                    emitCode("","muli","r3,r3,1000","int/float div: q1 *1000");
                    emitCode("","add", "r1,r3,r2", "int/float div: result = q1*1000 + q2");
                } else {
                    emitCode("","div","r1,r2,r1","div");
                }
            }
            case "%"   -> emitCode("","mod","r1,r2,r1","mod");
            case "and" -> {
                String andFalse = newLabel("andfalse");
                String andEnd   = newLabel("andend");
                emitCode("", "bz", "r2," + andFalse, "short-circuit: left is false");
                emitCode("", "bz", "r1," + andFalse, "short-circuit: right is false");
                emitCode("", "addi", "r1,r0,1", "and: true");
                emitCode("", "j", andEnd, "jump past false branch");
                emitCode(andFalse, "addi", "r1,r0,0", "and: false");
                emitCode(andEnd, "", "", "end and");
            }
            case "or"  -> {
                String orTrue = newLabel("ortrue");
                String orEnd  = newLabel("orend");
                emitCode("", "bnz", "r2," + orTrue, "short-circuit: left is true");
                emitCode("", "bnz", "r1," + orTrue, "short-circuit: right is true");
                emitCode("", "addi", "r1,r0,0", "or: false");
                emitCode("", "j", orEnd, "jump past true branch");
                emitCode(orTrue, "addi", "r1,r0,1", "or: true");
                emitCode(orEnd, "", "", "end or");
            }
            default    -> emitCode("","add","r1,r2,r1","op:" + n.value);
        }
    }

    private void genRelExpr(ASTNode n) {
        ASTNode relOp = child(n, 1);
        int t = allocTemp();
        genExpr(child(n, 0));
        emitCode("", "sw", tempAddr(t) + ",r1", "save left");
        genExpr(child(n, 2));
        emitCode("", "lw", "r2," + tempAddr(t), "restore left");
        freeTemp();
        String op = relOp != null ? relOp.value : "==";
        switch (op) {
            case "==" -> emitCode("","ceq","r1,r2,r1","eq");
            case "<>" -> emitCode("","cne","r1,r2,r1","ne");
            case "<"  -> emitCode("","clt","r1,r2,r1","lt");
            case "<=" -> emitCode("","cle","r1,r2,r1","le");
            case ">"  -> emitCode("","cgt","r1,r2,r1","gt");
            case ">=" -> emitCode("","cge","r1,r2,r1","ge");
            default   -> emitCode("","ceq","r1,r2,r1","relop:" + op);
        }
    }

    private void genFactor(ASTNode n) {
        if (n.children.size() == 1) { genExpr(child(n, 0)); return; }
        ASTNode op      = child(n, 0);
        ASTNode operand = child(n, 1);
        genExpr(operand);
        if (op == null) return;
        if ("sign".equals(op.kind) && "-".equals(op.value))
            emitCode("","sub","r1,r0,r1","negate");
        else if ("not".equals(op.kind))
            emitCode("","ceqi","r1,r1,0","boolean not");
    }

    private void genVariableLoad(ASTNode var) {
        ASTNode id  = child(var, 0);
        ASTNode idx = child(var, 1);

        String name = id != null ? id.value : null;
        SymTabEntry entry = lookupVar(name);

        if (idx != null && !idx.children.isEmpty()) {
            genArrayElemAddr(entry, idx);
            emitCode("", "lw", "r1,0(r11)", "load array element");
        } else if (entry != null && isRefParam(entry)) {
            emitCode("", "lw", "r11," + entry.memOffset + "(r14)", "load ref ptr");
            emitCode("", "lw", "r1,0(r11)", "deref ref param " + name);
        } else if (entry != null) {
            emitCode("", "lw", "r1," + entry.memOffset + "(r14)", "load " + name);
        } else {
            genMemberLoad(name);
        }
    }

    private void genMemberLoad(String name) {
        if (currentOwnerClass == null || name == null) {
            emitCode("", "addi", "r1,r0,0", "unresolved var " + name); return;
        }
        int off = memberOff(currentOwnerClass, name);
        emitCode("", "lw",   "r11,-8(r14)",  "load self ptr");
        emitCode("", "lw",   "r1," + off + "(r11)", "load member " + name);
    }

    private void genDotExpr(ASTNode dot) {
        ASTNode left  = child(dot, 0);
        ASTNode right = child(dot, 1);
        if (right == null) return;

        String leftType = getVarType(left);

        switch (right.kind) {
            case "variable" -> {
                ASTNode idxList = child(right, 1);
                String memberName = getMemberName(right);
                int mOff = memberOff(leftType, memberName);
                genObjectBaseAddr(left);

                if (idxList != null && !idxList.children.isEmpty()) {
                    SymTabEntry memberEntry = findMember(leftType, memberName);
                    if (memberEntry != null) {
                        emitCode("", "addi", "r11,r11," + mOff, "base of array member");
                        genArrayElemAddrFromBase(memberEntry, idxList, "r11");
                    }
                    emitCode("", "lw", "r1,0(r11)", "load array member element");
                } else {
                    emitCode("", "lw", "r1," + mOff + "(r11)", "load member " + memberName);
                }
            }
            case "functionCall" -> {
                genObjectBaseAddr(left);
                genMemberCall(right, leftType);
                emitCode("", "add", "r1,r0,r13", "move member call result to r1");
            }
            case "dot" -> {
                genDotExprChained(dot);
            }
        }
    }

    private void genDotExprChained(ASTNode dot) {
        ASTNode left  = child(dot, 0);
        ASTNode right = child(dot, 1);
        if (right == null) { genExpr(left); return; }

        genObjectBaseAddr(left);
        emitCode("", "add", "r12,r0,r11", "save left base");

        String leftType = getVarType(left);

        if ("variable".equals(right.kind)) {
            String mn  = getMemberName(right);
            int    off = memberOff(leftType, mn);
            emitCode("", "lw", "r1," + off + "(r12)", "chained member " + mn);
        } else if ("functionCall".equals(right.kind)) {
            emitCode("", "add", "r11,r0,r12", "restore self for chained call");
            genMemberCall(right, leftType);
            emitCode("", "add", "r1,r0,r13", "chained call result");
        } else if ("dot".equals(right.kind)) {
            emitCode("", "add", "r11,r0,r12", "restore base for chained dot");
            genDotChainFromBase(right, leftType, true);
        }
    }

    private void genDotChainFromBase(ASTNode dot, String currentType, boolean loadValue) {
        ASTNode left  = child(dot, 0);
        ASTNode right = child(dot, 1);
        if (left == null) return;

        String mn  = getMemberName(left);
        int    off = memberOff(currentType, mn);
        String memberType = getMemberTypeName(currentType, mn);

        if (right == null) {
            if (loadValue) {
                emitCode("", "lw", "r1," + off + "(r11)", "load member " + mn);
            } else {
                emitCode("", "addi", "r11,r11," + off, "addr of member " + mn);
            }
        } else if ("variable".equals(right.kind)) {
            emitCode("", "addi", "r11,r11," + off, "enter " + mn);
            String finalMn  = getMemberName(right);
            int    finalOff = memberOff(memberType, finalMn);
            if (loadValue) {
                emitCode("", "lw", "r1," + finalOff + "(r11)", "load member " + finalMn);
            } else {
                emitCode("", "addi", "r11,r11," + finalOff, "addr of member " + finalMn);
            }
        } else if ("assignStat".equals(right.kind)) {
            emitCode("", "addi", "r11,r11," + off, "enter " + mn);
            ASTNode leafVar = child(right, 0);
            String finalMn  = getMemberName(leafVar);
            int    finalOff = memberOff(memberType, finalMn);
            emitCode("", "addi", "r11,r11," + finalOff, "addr of member " + finalMn);
        } else if ("dot".equals(right.kind)) {
            emitCode("", "addi", "r11,r11," + off, "enter " + mn);
            genDotChainFromBase(right, memberType, loadValue);
        }
    }

    private String getMemberTypeName(String className, String memberName) {
        SymTabEntry m = findMember(className, memberName);
        return m != null ? m.type : null;
    }

    private void genLValueAddr(ASTNode lval) {
        if (lval == null) { emitCode("","add","r11,r0,r0","null lval"); return; }
        switch (lval.kind) {
            case "variable" -> genVarLValue(lval);
            case "dot"      -> genDotLValueAddr(lval);
            default -> {
                if (!lval.children.isEmpty()) genLValueAddr(child(lval, 0));
            }
        }
    }

    private void genVarLValue(ASTNode var) {
        ASTNode id  = child(var, 0);
        ASTNode idx = child(var, 1);
        String name = id != null ? id.value : null;
        SymTabEntry entry = lookupVar(name);

        if (entry == null) {
            if (currentOwnerClass != null) {
                int off = memberOff(currentOwnerClass, name);
                emitCode("","lw","r11,-8(r14)","self ptr");
                emitCode("","addi","r11,r11," + off,"member lval " + name);
            } else {
                emitCode("","add","r11,r0,r0","unresolved lval " + name);
            }
            return;
        }
        if (idx != null && !idx.children.isEmpty()) {
            genArrayElemAddr(entry, idx);
        } else if (isRefParam(entry)) {
            emitCode("","lw","r11," + entry.memOffset + "(r14)","load ref ptr lval");
        } else {
            emitCode("","addi","r11,r14," + entry.memOffset,"addr of " + name);
        }
    }

    private void genDotLValueAddr(ASTNode dot) {
        ASTNode left  = child(dot, 0);
        ASTNode right = child(dot, 1);
        if (right == null) { genLValueAddr(left); return; }

        String leftType = getVarType(left);

        if ("variable".equals(right.kind)) {
            ASTNode idxList = child(right, 1);
            String mn  = getMemberName(right);
            int    off = memberOff(leftType, mn);
            genObjectBaseAddr(left);
            if (idxList != null && !idxList.children.isEmpty()) {
                SymTabEntry memberEntry = findMember(leftType, mn);
                emitCode("","addi","r11,r11," + off,"base of array member");
                if (memberEntry != null)
                    genArrayElemAddrFromBase(memberEntry, idxList, "r11");
            } else {
                emitCode("","addi","r11,r11," + off,"dot lval " + mn);
            }
        } else if ("assignStat".equals(right.kind)) {
            ASTNode memberVar = child(right, 0);
            String mn  = getMemberName(memberVar);
            int    off = memberOff(leftType, mn);
            genObjectBaseAddr(left);
            emitCode("","addi","r11,r11," + off,"dot assignStat lval " + mn);
        } else if ("dot".equals(right.kind)) {
            genObjectBaseAddr(left);
            String leftType2 = getVarType(left);
            genDotChainFromBase(right, leftType2, false);
        }
    }

    private void genArrayElemAddr(SymTabEntry arr, ASTNode indexList) {
        if (arr == null || indexList == null) { emitCode("","add","r11,r0,r0","null arr"); return; }

        if (isRefParam(arr)) {
            emitCode("","lw","r11," + arr.memOffset + "(r14)","load array ref base ptr");
        } else {
            emitCode("","addi","r11,r14," + arr.memOffset,"base addr of array " + arr.name);
        }
        genArrayElemAddrFromBase(arr, indexList, "r11");
    }

    private void genArrayElemAddrFromBase(SymTabEntry arr, ASTNode indexList, String baseReg) {
        if (indexList == null || indexList.children.isEmpty()) return;

        List<Integer> dims   = arr != null ? arr.dimensions : null;
        int numIndices        = indexList.children.size();
        int elemSize          = arr != null ? elemSizeOf(arr.type) : 4;

        if (!"r11".equals(baseReg))
            emitCode("", "add", "r11,r0," + baseReg, "move base to r11");

        for (int k = 0; k < numIndices; k++) {
            int stride = elemSize;
            if (dims != null) {
                for (int m = k + 1; m < dims.size(); m++) {
                    int d = dims.get(m);
                    if (d > 0) stride *= d;
                }
            }

            ASTNode indice  = indexList.children.get(k);
            ASTNode idxExpr = child(indice, 0);
            int t = allocTemp();
            emitCode("", "sw", tempAddr(t) + ",r11", "save array base before index expr");
            genExpr(idxExpr);
            emitCode("", "lw", "r11," + tempAddr(t), "restore array base after index expr");
            freeTemp();
            emitCode("", "muli", "r1,r1," + stride,
                    k == 0 ? "index * stride " + stride
                           : "dim " + k + " index * stride " + stride);
            emitCode("", "add", "r11,r11,r1",
                    k == 0 ? "array element address" : "add dim " + k + " offset");
        }
    }

    private void genFreeCall(ASTNode funcCall) {
        ASTNode id      = child(funcCall, 0);
        ASTNode aParams = child(funcCall, 1);
        String  name    = id != null ? id.value : "?";

        SymTabEntry funcEntry = findFreeFunc(name);
        if (funcEntry == null) { emitCode("","addi","r13,r0,0","unresolved func " + name); return; }

        String  lbl  = funcLabel(funcEntry);
        SymTab  tab  = funcEntry.link;

        emitCode("", "", "", "call " + lbl);
        storeArgs(tab, aParams, currentFrameSize);

        emitCode("","subi","r14,r14," + currentFrameSize,"move SP for " + lbl);
        emitCode("","jl","r15," + lbl,"call " + lbl);
        emitCode("","addi","r14,r14," + currentFrameSize,"restore SP after " + lbl);
    }

    private void genMemberCall(ASTNode funcCall, String ownerClass) {
        ASTNode id      = child(funcCall, 0);
        ASTNode aParams = child(funcCall, 1);
        String  name    = id != null ? id.value : "?";

        SymTabEntry decl = findMemberFuncDecl(ownerClass, name);
        if (decl == null) {
            emitCode("","addi","r13,r0,0","unresolved member func " + ownerClass + "::" + name);
            return;
        }

        SymTab tab = decl.link;
        String lbl = funcLabel(ownerClass, name);

        int selfSlot = -8 - currentFrameSize;
        emitCode("","sw", selfSlot + "(r14),r11","store self ptr for " + lbl);
        storeArgs(tab, aParams, currentFrameSize);

        emitCode("","subi","r14,r14," + currentFrameSize,"move SP for " + lbl);
        emitCode("","jl","r15," + lbl,"call " + lbl);
        emitCode("","addi","r14,r14," + currentFrameSize,"restore SP after " + lbl);
    }

    private void storeArgs(SymTab tab, ASTNode aParams, int callerFS) {
        if (tab == null) return;
        List<SymTabEntry> params   = paramList(tab);
        List<ASTNode>     argNodes = aParams != null ? aParams.children : Collections.emptyList();

        for (int i = 0; i < params.size() && i < argNodes.size(); i++) {
            SymTabEntry param   = params.get(i);
            ASTNode     argNode = argNodes.get(i);
            int         slot    = param.memOffset - callerFS;

            if (isRefParam(param)) {
                genLValueAddr(argNode);
                emitCode("","sw", slot + "(r14),r11","pass array ref for " + param.name);
            } else if (!isBuiltinType(param.type)) {
                genObjectBaseAddr(argNode);
                emitCode("","sw", slot + "(r14),r11","pass obj addr for " + param.name);
            } else {
                genExpr(argNode);
                if ("float".equalsIgnoreCase(param.type) && !isFloatExpr(argNode))
                    emitCode("","muli","r1,r1,1000","int→float scale for " + param.name);
                emitCode("","sw", slot + "(r14),r1","store arg " + param.name);
            }
        }
    }

    private void genObjectBaseAddr(ASTNode obj) {
        if (obj == null) { emitCode("","add","r11,r0,r0","null obj"); return; }
        if ("variable".equals(obj.kind)) {
            ASTNode id   = child(obj, 0);
            ASTNode idx  = child(obj, 1);
            String  name = id != null ? id.value : null;
            SymTabEntry e = lookupVar(name);
            if (e != null) {
                if (idx != null && !idx.children.isEmpty()) {
                    genArrayElemAddr(e, idx);
                } else {
                    emitCode("","addi","r11,r14," + e.memOffset,"base addr of " + name);
                }
            } else if (currentOwnerClass != null) {
                int off = memberOff(currentOwnerClass, name);
                emitCode("","lw",  "r11,-8(r14)", "self ptr");
                emitCode("","addi","r11,r11," + off,"member obj base " + name);
            } else {
                emitCode("","add","r11,r0,r0","unresolved obj " + name);
            }
        } else if ("dot".equals(obj.kind)) {
            genDotLValueAddr(obj);
        }
    }

    private void genObjectAddr(ASTNode expr) {
        if (expr == null) return;
        if ("variable".equals(expr.kind)) {
            genObjectBaseAddr(expr);
        } else {
            genObjectBaseAddr(expr);
        }
    }

    private boolean isObjectCall(ASTNode rhs) {
        if (rhs == null) return false;
        if ("dot".equals(rhs.kind)) {
            ASTNode right = child(rhs, 1);
            if (right != null && "functionCall".equals(right.kind)) {
                ASTNode left = child(rhs, 0);
                String lt = getVarType(left);
                if (lt == null) return false;
                ASTNode idN = child(right, 0);
                String fn = idN != null ? idN.value : null;
                SymTabEntry fe = findMemberFuncDecl(lt, fn);
                if (fe != null) return !isBuiltinType(fe.type) && !"void".equalsIgnoreCase(fe.type);
            }
        }
        return false;
    }

    private void genObjectCallAndAssign(ASTNode lhs, ASTNode rhs) {
        ASTNode dotLeft  = child(rhs, 0);
        ASTNode dotRight = child(rhs, 1);
        String  ownerT   = getVarType(dotLeft);
        ASTNode idN      = child(dotRight, 0);
        String  fname    = idN != null ? idN.value : null;

        SymTabEntry fe = findMemberFuncDecl(ownerT, fname);
        if (fe == null) { emitCode("","addi","r1,r0,0","unresolved obj call"); return; }

        int retSize = classSizeCache.getOrDefault(fe.type.toLowerCase(), 4);
        String rbLabel = "rb_" + funcLabel(ownerT, fname);
        retbufSizes.put(funcLabel(ownerT, fname), retSize);

        genObjectBaseAddr(dotLeft);
        genMemberCall(dotRight, ownerT);


        genLValueAddr(lhs);
        emitCode("","add","r12,r0,r11","save dest");
        emitCode("","add","r11,r0,r13","src = retbuf");
        copyWords("r11","r12", retSize);
    }

    private void genObjectCallAndAssignMember(ASTNode objNode, ASTNode memberVar, ASTNode rhs) {
        ASTNode dotLeft  = child(rhs, 0);
        ASTNode dotRight = child(rhs, 1);
        String  ownerT   = getVarType(dotLeft);
        ASTNode idN      = child(dotRight, 0);
        String  fname    = idN != null ? idN.value : null;

        SymTabEntry fe = findMemberFuncDecl(ownerT, fname);
        if (fe == null) { emitCode("","addi","r1,r0,0","unresolved obj-member call"); return; }

        int    retSize  = classSizeCache.getOrDefault(fe.type.toLowerCase(), 4);
        String rbLabel  = "rb_" + funcLabel(ownerT, fname);
        retbufSizes.put(funcLabel(ownerT, fname), retSize);

        genObjectBaseAddr(dotLeft);
        genMemberCall(dotRight, ownerT);

        String objType    = getVarType(objNode);
        String memberName = getMemberName(memberVar);
        int    mOff       = memberOff(objType, memberName);
        genObjectBaseAddr(objNode);
        emitCode("","addi","r11,r11," + mOff,"offset to member " + memberName);

        emitCode("","add","r12,r0,r11","save dest addr");
        emitCode("","add","r11,r0,r13","src = retbuf");
        copyWords("r11", "r12", retSize);
    }

    private void copyWords(String srcReg, String dstReg, int size) {
        for (int off = 0; off < size; off += 4) {
            emitCode("","lw", "r1," + off + "(" + srcReg + ")", "copy word @" + off);
            emitCode("","sw",  off + "(" + dstReg + "),r1",     "to dest @" + off);
        }
    }

    private SymTabEntry lookupVar(String name) {
        if (name == null || currentFuncTable == null) return null;
        for (SymTabEntry e : currentFuncTable.entries) {
            if ((e.kind == SemTabEntryKind.VARIABLE || e.kind == SemTabEntryKind.PARAMETER)
                    && e.name.equalsIgnoreCase(name))
                return e;
        }
        return null;
    }

    private SymTabEntry findFreeFunc(String name) {
        if (globalTable == null) return null;
        for (SymTabEntry e : globalTable.entries) {
            if (e.kind == SemTabEntryKind.FUNCTION && e.name.equalsIgnoreCase(name)) return e;
        }
        return null;
    }

    private SymTabEntry findMemberFuncDecl(String className, String methName) {
        return findMemberFuncDecl(className, methName, new HashSet<>());
    }

    private SymTabEntry findMemberFuncDecl(String className, String methName, Set<String> visited) {
        if (className == null || methName == null) return null;
        if (!visited.add(className.toLowerCase())) return null;
        SymTabEntry cls = findClassEntry(className);
        if (cls == null || cls.link == null) return null;
        for (SymTabEntry e : cls.link.entries) {
            if (e.kind == SemTabEntryKind.MEMBER_FUNCTION_DECL
                    && e.name.equalsIgnoreCase(methName) && e.link != null)
                return e;
        }
        for (SymTab inh : cls.link.inheritedTables) {
            SymTabEntry inhClass = classEntryForTable(inh);
            if (inhClass != null) {
                SymTabEntry found = findMemberFuncDecl(inhClass.name, methName, visited);
                if (found != null) return found;
            }
        }
        return null;
    }

    private SymTabEntry findMember(String className, String memberName) {
        if (className == null || memberName == null) return null;
        SymTabEntry cls = findClassEntry(className);
        if (cls == null || cls.link == null) return null;
        for (SymTabEntry e : cls.link.entries) {
            if (e.kind == SemTabEntryKind.VARIABLE && e.name.equalsIgnoreCase(memberName)) return e;
        }
        return null;
    }

    private SymTabEntry findClassEntry(String name) {
        if (name == null || globalTable == null) return null;
        for (SymTabEntry e : globalTable.entries) {
            if (e.kind == SemTabEntryKind.CLASS && e.name.equalsIgnoreCase(name)) return e;
        }
        return null;
    }

    private SymTabEntry classEntryForTable(SymTab tab) {
        if (tab == null || globalTable == null) return null;
        for (SymTabEntry e : globalTable.entries) {
            if (e.kind == SemTabEntryKind.CLASS && e.link == tab) return e;
        }
        return null;
    }

    private SymTabEntry findProgramEntry() {
        if (globalTable == null) return null;
        for (SymTabEntry e : globalTable.entries)
            if (e.kind == SemTabEntryKind.PROGRAM) return e;
        return null;
    }

    private List<SymTabEntry> paramList(SymTab tab) {
        List<SymTabEntry> out = new ArrayList<>();
        if (tab == null) return out;
        for (SymTabEntry e : tab.entries)
            if (e.kind == SemTabEntryKind.PARAMETER) out.add(e);
        return out;
    }

    private int rawTypeSize(String typeName, List<Integer> dims) {
        if (typeName == null) return 4;
        String t = typeName.toLowerCase();

        if (dims != null) for (int d : dims) if (d < 0) return 4;

        int base;
        if ("integer".equals(t) || "float".equals(t)) base = 4;
        else {
            if (!classSizeCache.containsKey(t)) return -1;
            base = classSizeCache.get(t);
        }
        if (dims == null || dims.isEmpty()) return base;
        int total = base;
        for (int d : dims) total *= d;
        return total;
    }

    private int elemSizeOf(String typeName) {
        if (typeName == null) return 4;
        String t = typeName.toLowerCase();
        if ("integer".equals(t) || "float".equals(t)) return 4;
        return classSizeCache.getOrDefault(t, 4);
    }

    private boolean isFloatExpr(ASTNode expr) {
        return "float".equalsIgnoreCase(getExprType(expr));
    }

    private String getExprType(ASTNode expr) {
        if (expr == null) return "integer";
        switch (expr.kind) {
            case "floatnum" -> { return "float"; }
            case "intnum"   -> { return "integer"; }
            case "variable" -> {
                ASTNode id = child(expr, 0);
                String  nm = id != null ? id.value : null;
                SymTabEntry e = lookupVar(nm);
                if (e != null) return e.type != null ? e.type : "integer";
                if (currentOwnerClass != null) {
                    SymTabEntry m = findMember(currentOwnerClass, nm);
                    if (m != null) return m.type != null ? m.type : "integer";
                }
                return "integer";
            }
            case "factor" -> {
                ASTNode op  = child(expr, 0);
                ASTNode sub = child(expr, 1);
                return getExprType(sub != null ? sub : op);
            }
            case "addOp", "multOp" -> {
                String l = getExprType(child(expr, 0));
                String r = getExprType(child(expr, 1));
                return ("float".equalsIgnoreCase(l) || "float".equalsIgnoreCase(r))
                       ? "float" : "integer";
            }
            case "relExpr" -> { return "integer"; }
            case "dot"     -> { return resolveDotChainType(expr, null); }
            case "functionCall" -> {
                ASTNode idN  = child(expr, 0);
                String fname = idN != null ? idN.value : null;
                SymTabEntry fe = findFreeFunc(fname);
                return fe != null && fe.type != null ? fe.type : "integer";
            }
            default -> { return "integer"; }
        }
    }

    private String resolveDotChainType(ASTNode node, String ownerType) {
        if (node == null) return "integer";
        if ("variable".equals(node.kind)) {
            if (ownerType == null) {
                ASTNode id = child(node, 0);
                SymTabEntry e = lookupVar(id != null ? id.value : null);
                if (e != null) return e.type != null ? e.type : "integer";
                return "integer";
            }
            SymTabEntry m = findMember(ownerType, getMemberName(node));
            return m != null && m.type != null ? m.type : "integer";
        }
        if ("functionCall".equals(node.kind)) {
            ASTNode idN = child(node, 0);
            String fname = idN != null ? idN.value : null;
            if (ownerType != null) {
                SymTabEntry fe = findMemberFuncDecl(ownerType, fname);
                return fe != null && fe.type != null ? fe.type : "integer";
            }
            SymTabEntry fe = findFreeFunc(fname);
            return fe != null && fe.type != null ? fe.type : "integer";
        }
        if ("dot".equals(node.kind)) {
            ASTNode left  = child(node, 0);
            ASTNode right = child(node, 1);
            if (right == null) return resolveDotChainType(left, ownerType);
            String leftType;
            if (ownerType == null) {
                leftType = getVarType(left);
            } else {
                SymTabEntry m = findMember(ownerType, getMemberName(left));
                leftType = m != null ? m.type : null;
            }
            return resolveDotChainType(right, leftType);
        }
        return "integer";
    }

    private String getChainedTerminalMemberType(ASTNode dot) {
        ASTNode left  = child(dot, 0);
        ASTNode right = child(dot, 1);
        String ownerType = getVarType(left);
        return resolveAssignChainType(right, ownerType);
    }

    private String resolveAssignChainType(ASTNode node, String ownerType) {
        if (node == null || ownerType == null) return null;
        if ("assignStat".equals(node.kind)) {
            ASTNode memberVar = child(node, 0);
            SymTabEntry m = findMember(ownerType, getMemberName(memberVar));
            return m != null ? m.type : null;
        }
        if ("dot".equals(node.kind)) {
            ASTNode left  = child(node, 0);
            ASTNode right = child(node, 1);
            SymTabEntry m = findMember(ownerType, getMemberName(left));
            String nextOwner = m != null ? m.type : null;
            return resolveAssignChainType(right, nextOwner);
        }
        return null;
    }

    private boolean isBuiltinType(String t) {
        if (t == null) return false;
        String l = t.toLowerCase();
        return "integer".equals(l) || "float".equals(l) || "void".equals(l);
    }

    private boolean isRefParam(SymTabEntry e) {
        if (e == null || e.dimensions == null) return false;
        for (int d : e.dimensions) if (d < 0) return true;
        return false;
    }

    private int memberOff(String className, String memberName) {
        if (className == null || memberName == null) return 0;
        String key = className.toLowerCase() + ":" + memberName.toLowerCase();
        Integer cached = memberOffsetCache.get(key);
        if (cached != null) return cached;

        SymTabEntry cls = findClassEntry(className);
        if (cls != null && cls.link != null) {
            for (SymTabEntry m : cls.link.entries) {
                if (m.kind == SemTabEntryKind.VARIABLE && m.name.equalsIgnoreCase(memberName))
                    return m.memOffset;
            }
        }
        return 0;
    }

    private String getVarType(ASTNode varNode) {
        if (varNode == null) return null;
        if ("variable".equals(varNode.kind)) {
            ASTNode id = child(varNode, 0);
            String name = id != null ? id.value : null;
            SymTabEntry e = lookupVar(name);
            if (e != null) return e.type;
            if (currentOwnerClass != null) {
                SymTabEntry m = findMember(currentOwnerClass, name);
                if (m != null) return m.type;
            }
        }
        return null;
    }

    private String getMemberName(ASTNode varOrId) {
        if (varOrId == null) return null;
        if ("variable".equals(varOrId.kind)) {
            ASTNode id = child(varOrId, 0);
            return id != null ? id.value : null;
        }
        if ("id".equals(varOrId.kind)) return varOrId.value;
        return null;
    }

    private ASTNode child(ASTNode n, int i) {
        if (n == null || i < 0 || i >= n.children.size()) return null;
        return n.children.get(i);
    }

    private String funcLabel(SymTabEntry e) {
        if (e.kind == SemTabEntryKind.PROGRAM) return "main";
        if (e.ownerClass != null) return e.ownerClass + "_" + e.name;
        return e.name;
    }

    private String funcLabel(String ownerClass, String name) {
        if (ownerClass != null) return ownerClass + "_" + name;
        return name;
    }

    private String newLabel(String prefix) {
        return prefix + "_" + (labelCounter++);
    }

    private int allocTemp() {
        int t = tempIdx++;
        if (t >= MAX_TEMPS)
            throw new IllegalStateException("Temp overflow: expression nesting > " + MAX_TEMPS);
        return t;
    }

    private void freeTemp() {
        if (tempIdx > 0) tempIdx--;
    }

    private String tempAddr(int idx) {
        return (-currentBaseFrameSize - (idx + 1) * 4) + "(r14)";
    }

    private static String labelCol(String lbl) {
        if (lbl == null || lbl.isEmpty()) return "            ";
        int pad = 12 - lbl.length();
        if (pad <= 0) pad = 1;
        return lbl + " ".repeat(pad);
    }

    private void emitCode(String lbl, String op, String operands, String comment) {
        StringBuilder sb = new StringBuilder();
        sb.append(labelCol(lbl));
        if (op != null && !op.isEmpty()) {
            sb.append(String.format("%-8s", op));
            if (operands != null && !operands.isEmpty()) sb.append(operands);
        }
        if (comment != null && !comment.isEmpty()) sb.append("  % ").append(comment);
        sb.append("\n");
        codeSection.append(sb);
    }

    private void emitData(String lbl, String dir, String operands, String comment) {
        StringBuilder sb = new StringBuilder();
        sb.append(labelCol(lbl));
        if (dir != null && !dir.isEmpty()) sb.append(String.format("%-8s", dir));
        if (operands != null && !operands.isEmpty()) sb.append(operands);
        if (comment != null && !comment.isEmpty()) sb.append("  % ").append(comment);
        sb.append("\n");
        dataSection.append(sb);
    }

    private void emitDataSection() {

        for (Map.Entry<String, Integer> rb : retbufSizes.entrySet())
            emitData("rb_" + rb.getKey(), "res", String.valueOf(rb.getValue()),
                     "return buffer for " + rb.getKey());

    }

    private static String newlibCode() {
        return
            "           align\n" +
            "% putint: print integer in r1\n" +
            "% Uses: r1,r2,r3,r4,r5. Link: r15.\n" +
            "putint     add    r2,r0,r0\n" +
            "           add    r3,r0,r0\n" +
            "           addi   r4,r0,putbuf_end\n" +
            "           cge    r5,r1,r0\n" +
            "           bnz    r5,putint1\n" +
            "           addi   r3,r0,1\n" +
            "           sub    r1,r0,r1\n" +
            "putint1    modi   r2,r1,10\n" +
            "           addi   r2,r2,48\n" +
            "           subi   r4,r4,1\n" +
            "           sb     0(r4),r2\n" +
            "           divi   r1,r1,10\n" +
            "           bnz    r1,putint1\n" +
            "           bz     r3,putint2\n" +
            "           addi   r2,r0,45\n" +
            "           subi   r4,r4,1\n" +
            "           sb     0(r4),r2\n" +
            "putint2    lb     r2,0(r4)\n" +
            "           putc   r2\n" +
            "           addi   r4,r4,1\n" +
            "           cgei   r5,r4,putbuf_end\n" +
            "           bz     r5,putint2\n" +
            "           jr     r15\n" +
            "           res    20\n" +
            "putbuf_end\n" +
            "\n" +
            "% getint: read integer from stdin into r1\n" +
            "% Uses: r1,r2,r3,r4. Link: r15.\n" +
            "getint     add    r1,r0,r0\n" +
            "           add    r2,r0,r0\n" +
            "           add    r3,r0,r0\n" +
            "getint1    getc   r2\n" +
            "           ceqi   r4,r2,32\n" +
            "           bnz    r4,getint1\n" +
            "           ceqi   r4,r2,43\n" +
            "           bnz    r4,getint2\n" +
            "           ceqi   r4,r2,45\n" +
            "           bz     r4,getint3\n" +
            "           addi   r3,r0,1\n" +
            "getint2    getc   r2\n" +
            "getint3    ceqi   r4,r2,10\n" +
            "           bnz    r4,getint5\n" +
            "           cgei   r4,r2,48\n" +
            "           bz     r4,getint4\n" +
            "           clei   r4,r2,57\n" +
            "           bz     r4,getint4\n" +
            "           muli   r1,r1,10\n" +
            "           add    r1,r1,r2\n" +
            "           subi   r1,r1,48\n" +
            "           j      getint2\n" +
            "getint4    addi   r2,r0,63\n" +
            "           putc   r2\n" +
            "           j      getint\n" +
            "getint5    bz     r3,getint6\n" +
            "           sub    r1,r0,r1\n" +
            "getint6    jr     r15\n" +
            "\n" +
            "% getfloat: read fixed-point float (*1000) from stdin into r1\n" +
            "% Reads sign, integer digits, optional '.' then up to 3 frac digits.\n" +
            "% e.g. \"3.5\" -> 3500,  \"-2.0\" -> -2000,  \"42\" -> 42000\n" +
            "% Uses: r1,r2,r3,r4,r5. Link: r15.\n" +
            "getfloat   add    r1,r0,r0\n" +
            "           add    r2,r0,r0\n" +
            "           add    r3,r0,r0\n" +
            "getflt1    getc   r2\n" +
            "           ceqi   r4,r2,32\n" +
            "           bnz    r4,getflt1\n" +
            "           ceqi   r4,r2,43\n" +
            "           bnz    r4,getflt2\n" +
            "           ceqi   r4,r2,45\n" +
            "           bz     r4,getflt3\n" +
            "           addi   r3,r0,1\n" +
            "getflt2    getc   r2\n" +
            "getflt3    ceqi   r4,r2,10\n" +
            "           bnz    r4,getflt8\n" +
            "           ceqi   r4,r2,46\n" +
            "           bnz    r4,getflt5\n" +
            "           cgei   r4,r2,48\n" +
            "           bz     r4,getfltE\n" +
            "           clei   r4,r2,57\n" +
            "           bz     r4,getfltE\n" +
            "           muli   r1,r1,10\n" +
            "           add    r1,r1,r2\n" +
            "           subi   r1,r1,48\n" +
            "           j      getflt2\n" +
            "getflt5    muli   r1,r1,1000\n" +
            "           addi   r5,r0,100\n" +
            "getflt6    bz     r5,getflt7\n" +
            "           getc   r2\n" +
            "           ceqi   r4,r2,10\n" +
            "           bnz    r4,getfltD\n" +
            "           cgei   r4,r2,48\n" +
            "           bz     r4,getfltE\n" +
            "           clei   r4,r2,57\n" +
            "           bz     r4,getfltE\n" +
            "           subi   r2,r2,48\n" +
            "           mul    r2,r2,r5\n" +
            "           add    r1,r1,r2\n" +
            "           divi   r5,r5,10\n" +
            "           j      getflt6\n" +
            "getflt7    getc   r2\n" +
            "           ceqi   r4,r2,10\n" +
            "           bz     r4,getflt7\n" +
            "           j      getfltD\n" +
            "getflt8    muli   r1,r1,1000\n" +
            "getfltD    bz     r3,getfltF\n" +
            "           sub    r1,r0,r1\n" +
            "getfltF    jr     r15\n" +
            "getfltE    addi   r2,r0,63\n" +
            "           putc   r2\n" +
            "           j      getfloat\n" +
            "\n" +
            "% putfloat: print fixed-point float (*1000) in r1\n" +
            "% e.g. r1=3500 prints \"3.500\",  r1=-2000 prints \"-2.000\"\n" +
            "% Uses: r1,r2,r3,r4,r5. Link: r15.\n" +
            "putfloat   add    r2,r0,r0\n" +
            "           cge    r5,r1,r0\n" +
            "           bnz    r5,putflt1\n" +
            "           addi   r2,r0,1\n" +
            "           sub    r1,r0,r1\n" +
            "putflt1    modi   r3,r1,1000\n" +
            "           divi   r1,r1,1000\n" +
            "           bz     r2,putflt2\n" +
            "           addi   r4,r0,45\n" +
            "           putc   r4\n" +
            "putflt2    add    r2,r0,r0\n" +
            "           addi   r4,r0,putflt_ibuf_end\n" +
            "putflt3    modi   r2,r1,10\n" +
            "           addi   r2,r2,48\n" +
            "           subi   r4,r4,1\n" +
            "           sb     0(r4),r2\n" +
            "           divi   r1,r1,10\n" +
            "           bnz    r1,putflt3\n" +
            "putflt4    lb     r2,0(r4)\n" +
            "           putc   r2\n" +
            "           addi   r4,r4,1\n" +
            "           cgei   r5,r4,putflt_ibuf_end\n" +
            "           bz     r5,putflt4\n" +
            "           addi   r4,r0,46\n" +
            "           putc   r4\n" +
            "           divi   r1,r3,100\n" +
            "           modi   r3,r3,100\n" +
            "           addi   r1,r1,48\n" +
            "           putc   r1\n" +
            "           divi   r1,r3,10\n" +
            "           modi   r3,r3,10\n" +
            "           addi   r1,r1,48\n" +
            "           putc   r1\n" +
            "           addi   r1,r3,48\n" +
            "           putc   r1\n" +
            "           jr     r15\n" +
            "           res    10\n" +
            "putflt_ibuf_end\n";
    }
}
