import java.io.*;
import java.util.*;

public final class ASTOutput {
    private ASTOutput() {}

    public static void writeText(ASTNode root, Writer out) throws IOException {
        BufferedWriter bw = new BufferedWriter(out);
        if (root != null) {
            writeTextNode(root, bw, 0);
        }
        bw.flush();
    }

    private static void writeTextNode(ASTNode node, BufferedWriter bw, int depth) throws IOException {
        for (int i = 0; i < depth; i++) bw.write("| ");
        bw.write(displayName(node));
        bw.newLine();
        for (ASTNode child : node.children) {
            writeTextNode(child, bw, depth + 1);
        }
    }

    public static void writeDot(ASTNode root, Writer out) throws IOException {
        BufferedWriter bw = new BufferedWriter(out);
        bw.write("digraph AST {\n");
        bw.write("node [shape=record];\n");
        bw.write(" node [fontname=Sans];charset=\"UTF-8\" splines=true splines=spline rankdir =LR\n");
        if (root != null) {
            writeDotNode(root, bw);
        }
        bw.write("}\n");
        bw.flush();
    }

    private static void writeDotNode(ASTNode node, BufferedWriter bw) throws IOException {
        bw.write(node.id + "[label=\"");
        bw.write(escape(displayName(node)));
        bw.write("\"];");
        bw.newLine();

        for (ASTNode child : node.children) {
            bw.write(node.id + "->" + child.id + ";\n");
            writeDotNode(child, bw);
        }
    }

    private static boolean isListNode(String kind) {
        String k = kind.toLowerCase(Locale.ROOT);
        return k.endsWith("list");
    }

    public static String displayName(ASTNode node) {
        String base = prettyKind(node.kind);
        if (node.value != null && !node.value.isEmpty()) {
            return base + " | " + node.value;
        }
        return base;
    }

    private static String prettyKind(String kind) {
        switch (kind) {
            case "prog": return "Prog";
            case "classList": return "ClassList";
            case "classDecl": return "ClassDecl";
            case "memberList": return "MemberList";
            case "memberDecl": return "MemberDecl";
            case "inherList": return "InherList";
            case "varDecl": return "VarDecl";
            case "arrayList": return "ArrayList";
            case "funcDecl": return "FuncDecl";
            case "returnType": return "ReturnType";
            case "fparamList": return "FParamList";
            case "fparam": return "FParam";
            case "funcDefList": return "FuncDefList";
            case "funcDef": return "FuncDef";
            case "scopeSpec": return "ScopeSpec";
            case "funcBody": return "FuncBody";
            case "varDeclList": return "VarDeclList";
            case "statementList": return "StatementList";
            case "statement": return "Statement";
            case "assignStat": return "AssignStat";
            case "ifStat": return "IfStat";
            case "whileStat": return "WhileStat";
            case "readStat": return "ReadStat";
            case "writeStat": return "WriteStat";
            case "returnStat": return "ReturnStat";
            case "statBlock": return "StatBlock";
            case "expr": return "Expr";
            case "arithExpr": return "ArithExpr";
            case "relExpr": return "RelExpr";
            case "term": return "Term";
            case "factor": return "Factor";
            case "variable": return "Variable";
            case "indexList": return "IndexList";
            case "indice": return "Indice";
            case "idnestList": return "IdNestList";
            case "idnest": return "IdNest";
            case "aParams": return "AParams";
            case "functionCall": return "FunctionCall";
            case "addTail": return "AddTail";
            case "multTail": return "MultTail";
            case "dot": return "Dot";
            case "id": return "Id";
            case "type": return "Type";
            case "intnum": return "IntNum";
            case "floatnum": return "FloatNum";
            case "void": return "Void";
            case "assignOp": return "AssignOp";
            case "relOp": return "RelOp";
            case "multOp": return "MultOp";
            case "addOp": return "AddOp";
            case "sign": return "Sign";
            case "not": return "Not";
            case "visibility": return "Visibility";
            default:
                if (kind == null || kind.isEmpty()) return "?";
                return Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
        }
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
