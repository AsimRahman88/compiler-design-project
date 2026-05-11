import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

public final class SemanticActions {
    private static final Object EPSILON_MARKER = new Object();

    private SemanticActions() {}

    public static boolean isAction(String sym) {
        return sym != null && sym.matches("A\\d+");
    }

    public static void execute(String action, Deque<Object> stack, Token lastMatched) {
        switch (action) {
            case "A1": stack.push(createLeaf("addOp", lastMatched)); break;
            case "A2": stack.push(createLeaf("addOp", lastMatched)); break;
            case "A3": stack.push(createLeaf("addOp", lastMatched)); break;
            case "A4": stack.push(EPSILON_MARKER); break;
            case "A5": stack.push(createSubtreeUntilEpsilon("aParams", stack)); break;
            case "A6": stack.push(new ASTNode("aParams")); break;
            case "A7": stack.push(EPSILON_MARKER); break;
            case "A8": stack.push(createSubtreeUntilEpsilon("arithExpr", stack)); break;
            case "A9": stack.push(createLeaf("intnum", lastMatched)); break;
            case "A10": stack.push(new ASTNode("unsized")); break;
            case "A11": stack.push(createLeaf("assignOp", lastMatched)); break;
            case "A12": stack.push(createLeaf("id", lastMatched)); break;
            case "A13": stack.push(EPSILON_MARKER); break;
            case "A14": stack.push(createSubtreeUntilEpsilon("memberList", stack)); break;
            case "A15": stack.push(createSubtreeByCount("classDecl", 3, stack)); break;
            case "A16": stack.push(createSubtreeByCount("expr", 1, stack)); break;
            case "A17": stack.push(createSubtreeByCount("relExpr", 3, stack)); break;
            case "A18": stack.push(createSubtreeByCount("factor", 1, stack)); break;
            case "A19": stack.push(createLeaf("intnum", lastMatched)); break;
            case "A20": stack.push(createSubtreeByCount("factor", 1, stack)); break;
            case "A21": stack.push(createLeaf("floatnum", lastMatched)); break;
            case "A22": stack.push(createSubtreeByCount("factor", 1, stack)); break;
            case "A23": stack.push(createSubtreeByCount("factor", 1, stack)); break;
            case "A24": stack.push(createLeaf("not", lastMatched)); break;
            case "A25": stack.push(createSubtreeByCount("factor", 2, stack)); break;
            case "A26": stack.push(createSubtreeByCount("factor", 2, stack)); break;
            case "A27": stack.push(createLeaf("id", lastMatched)); break;
            case "A28": stack.push(createSubtreeByCount("functionCall", 2, stack)); break;
            case "A29": stack.push(EPSILON_MARKER); break;
            case "A30": stack.push(createSubtreeUntilEpsilon("indexList", stack)); break;
            case "A31": stack.push(createSubtreeByCount("variable", 2, stack)); break;
            case "A32": stack.push(createLeaf("id", lastMatched)); break;
            case "A33": stack.push(createSubtreeByCount("dot", 2, stack)); break;
            case "A34": stack.push(EPSILON_MARKER); break;
            case "A35": stack.push(createLeaf("id", lastMatched)); break;
            case "A36": stack.push(EPSILON_MARKER); break;
            case "A37": stack.push(createSubtreeUntilEpsilon("arrayList", stack)); break;
            case "A38": stack.push(createSubtreeByCount("fparam", 3, stack)); break;
            case "A39": stack.push(createSubtreeUntilEpsilon("fparamList", stack)); break;
            case "A40": stack.push(new ASTNode("fparamList")); break;
            case "A41": stack.push(createLeaf("id", lastMatched)); break;
            case "A42": stack.push(EPSILON_MARKER); break;
            case "A43": stack.push(createSubtreeUntilEpsilon("arrayList", stack)); break;
            case "A44": stack.push(createSubtreeByCount("fparam", 3, stack)); break;
            case "A45": stack.push(EPSILON_MARKER); break;
            case "A46": stack.push(createSubtreeUntilEpsilon("statementList", stack)); break;
            case "A47": stack.push(createSubtreeByCount("funcBody", 2, stack)); break;
            case "A48": stack.push(createSubtreeByCount("returnType", 1, stack)); break;
            case "A49": stack.push(createLeaf("void", lastMatched)); break;
            case "A50": stack.push(createSubtreeByCount("returnType", 1, stack)); break;
            case "A51": stack.push(createSubtreeByCount("funcDef", 2, stack)); break;
            case "A52": stack.push(createLeaf("id", lastMatched)); break;
            case "A53": stack.push(createSubtreeByCount("funcHead", 4, stack)); break;
            case "A54": stack.push(createLeaf("id", lastMatched)); break;
            case "A55": stack.push(createSubtreeByCount("scopeSpec", 1, stack)); break;
            case "A56": stack.push(new ASTNode("scopeSpec")); break;
            case "A57": stack.push(createSubtreeByCount("indice", 1, stack)); break;
            case "A58": stack.push(createLeaf("type", lastMatched)); break;
            case "A59": stack.push(createLeaf("id", lastMatched)); break;
            case "A60": stack.push(EPSILON_MARKER); break;
            case "A61": stack.push(createSubtreeUntilEpsilon("arrayList", stack)); break;
            case "A62": stack.push(createSubtreeByCount("varDecl", 3, stack)); break;
            case "A63": stack.push(createLeaf("type", lastMatched)); break;
            case "A64": stack.push(createLeaf("id", lastMatched)); break;
            case "A65": stack.push(EPSILON_MARKER); break;
            case "A66": stack.push(createSubtreeUntilEpsilon("arrayList", stack)); break;
            case "A67": stack.push(createSubtreeByCount("varDecl", 3, stack)); break;
            case "A68": stack.push(createLeaf("id", lastMatched)); break;
            case "A69": stack.push(createSubtreeByCount("funcDecl", 3, stack)); break;
            case "A70": stack.push(createLeaf("id", lastMatched)); break;
            case "A71": stack.push(EPSILON_MARKER); break;
            case "A72": stack.push(createSubtreeUntilEpsilon("arrayList", stack)); break;
            case "A73": stack.push(createSubtreeByCount("varDecl", 3, stack)); break;
            case "A74": stack.push(createLeaf("multOp", lastMatched)); break;
            case "A75": stack.push(createLeaf("multOp", lastMatched)); break;
            case "A76": stack.push(createLeaf("multOp", lastMatched)); break;
            case "A77": stack.push(EPSILON_MARKER); break;
            case "A78": stack.push(createLeaf("id", lastMatched)); break;
            case "A79": stack.push(createSubtreeUntilEpsilon("inherList", stack)); break;
            case "A80": stack.push(new ASTNode("inherList")); break;
            case "A81": stack.push(EPSILON_MARKER); break;
            case "A82": stack.push(createSubtreeUntilEpsilon("varDeclList", stack)); break;
            case "A83": stack.push(new ASTNode("varDeclList")); break;
            case "A84": stack.push(EPSILON_MARKER); break;
            case "A85": stack.push(createSubtreeUntilEpsilon("classList", stack)); break;
            case "A86": stack.push(EPSILON_MARKER); break;
            case "A87": stack.push(createSubtreeUntilEpsilon("funcDefList", stack)); break;
            case "A88": stack.push(createSubtreeByCount("prog", 3, stack)); break;
            case "A89": stack.push(createSubtreeByCount("relExpr", 3, stack)); break;
            case "A90": stack.push(createLeaf("relOp", lastMatched)); break;
            case "A91": stack.push(createLeaf("relOp", lastMatched)); break;
            case "A92": stack.push(createLeaf("relOp", lastMatched)); break;
            case "A93": stack.push(createLeaf("relOp", lastMatched)); break;
            case "A94": stack.push(createLeaf("relOp", lastMatched)); break;
            case "A95": stack.push(createLeaf("relOp", lastMatched)); break;
            case "A96": stack.push(createSubtreeByCount("memberDecl", 2, stack)); break;
            case "A97": stack.push(createLeaf("id", lastMatched)); break;
            case "A98": stack.push(createSubtreeByCount("addTail", 2, stack)); break;
            case "A99": stack.push(createSubtreeByCount("multTail", 2, stack)); break;
            case "A100": stack.push(createLeaf("sign", lastMatched)); break;
            case "A101": stack.push(createLeaf("sign", lastMatched)); break;
            case "A102": stack.push(EPSILON_MARKER); break;
            case "A103": stack.push(createSubtreeUntilEpsilon("statementList", stack)); break;
            case "A104": stack.push(createSubtreeByCount("statBlock", 1, stack)); break;
            case "A105": stack.push(createSubtreeByCount("statBlock", 1, stack)); break;
            case "A106": stack.push(new ASTNode("statBlock")); break;
            case "A107": stack.push(createSubtreeByCount("statement", 1, stack)); break;
            case "A108": stack.push(createSubtreeByCount("ifStat", 3, stack)); break;
            case "A109": stack.push(createSubtreeByCount("statement", 1, stack)); break;
            case "A110": stack.push(createSubtreeByCount("whileStat", 2, stack)); break;
            case "A111": stack.push(createSubtreeByCount("statement", 1, stack)); break;
            case "A112": stack.push(createSubtreeByCount("readStat", 1, stack)); break;
            case "A113": stack.push(createSubtreeByCount("statement", 1, stack)); break;
            case "A114": stack.push(createSubtreeByCount("writeStat", 1, stack)); break;
            case "A115": stack.push(createSubtreeByCount("statement", 1, stack)); break;
            case "A116": stack.push(createSubtreeByCount("returnStat", 1, stack)); break;
            case "A117": stack.push(createSubtreeByCount("statement", 1, stack)); break;
            case "A118": stack.push(createLeaf("id", lastMatched)); break;
            case "A119": stack.push(createSubtreeByCount("functionCall", 2, stack)); break;
            case "A120": stack.push(EPSILON_MARKER); break;
            case "A121": stack.push(createSubtreeUntilEpsilon("indexList", stack)); break;
            case "A122": stack.push(createSubtreeByCount("variable", 2, stack)); break;
            case "A123": stack.push(createLeaf("id", lastMatched)); break;
            case "A124": stack.push(createSubtreeByCount("dot", 2, stack)); break;
            case "A125": stack.push(createLeaf("id", lastMatched)); break;
            case "A126": stack.push(createSubtreeByCount("dot", 2, stack)); break;
            case "A127": stack.push(createSubtreeByCount("assignStat", 3, stack)); break;
            case "A128": stack.push(EPSILON_MARKER); break;
            case "A129": stack.push(createSubtreeUntilEpsilon("term", stack)); break;
            case "A130": stack.push(createLeaf("type", lastMatched)); break;
            case "A131": stack.push(createLeaf("type", lastMatched)); break;
            case "A132": stack.push(createLeaf("type", lastMatched)); break;
            case "A133": stack.push(createLeaf("id", lastMatched)); break;
            case "A134": stack.push(EPSILON_MARKER); break;
            case "A135": stack.push(createSubtreeUntilEpsilon("arrayList", stack)); break;
            case "A136": stack.push(createSubtreeByCount("varDecl", 3, stack)); break;
            case "A137": stack.push(createLeaf("id", lastMatched)); break;
            case "A138": stack.push(createSubtreeByCount("functionCall", 2, stack)); break;
            case "A139": stack.push(createLeaf("id", lastMatched)); break;
            case "A140": stack.push(createSubtreeByCount("dot", 2, stack)); break;
            case "A141": stack.push(EPSILON_MARKER); break;
            case "A142": stack.push(createSubtreeUntilEpsilon("indexList", stack)); break;
            case "A143": stack.push(createSubtreeByCount("variable", 2, stack)); break;
            case "A144": stack.push(createLeaf("id", lastMatched)); break;
            case "A145": stack.push(createSubtreeByCount("dot", 2, stack)); break;
            case "A146": stack.push(createLeaf("visibility", lastMatched)); break;
            case "A147": stack.push(createLeaf("visibility", lastMatched)); break;
            default:
                throw new IllegalStateException("Unknown semantic action: " + action);
        }
    }

    static ASTNode createLeaf(String kind, Token tok) {
        if (tok == null) return null;

        String value = tok.getLexeme();
        if (value == null) return null;

        if (".".equals(value)) {
            return null;
        }

        return new ASTNode(kind, value).withSource(tok);
    }

    private static ASTNode createSubtreeByCount(String name, int count, Deque<Object> stack) {
        List<ASTNode> children = new ArrayList<>();

        while (!stack.isEmpty() && children.size() < count) {
            Object obj = stack.pop();

            if (obj == EPSILON_MARKER) {
                continue;
            }

            if (obj instanceof ASTNode node) {
                children.add(node);
            }
        }

        if (children.size() != count) {
            throw new IllegalStateException(
                    "Semantic action error while creating subtree '" + name +
                            "': expected " + count + " AST child(ren), but found " + children.size() + "."
            );
        }

        Collections.reverse(children);

        ASTNode node = new ASTNode(name);
        node.addChildren(children);
        return node;
    }

    private static ASTNode createSubtreeUntilEpsilon(String name, Deque<Object> stack) {
        List<ASTNode> children = new ArrayList<>();
        while (!stack.isEmpty()) {
            Object obj = stack.pop();
            if (obj == EPSILON_MARKER) break;
            if (obj instanceof ASTNode) {
                children.add((ASTNode) obj);
            }
        }
        Collections.reverse(children);

        ASTNode node = new ASTNode(name);
        node.addChildren(children);
        return node;
    }
}
