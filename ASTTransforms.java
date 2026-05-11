import java.util.*;

public final class ASTTransforms {
    private ASTTransforms() {}

    public static ASTNode normalize(ASTNode node) {
        if (node == null) return null;

        List<ASTNode> normalizedChildren = new ArrayList<>();
        for (ASTNode child : node.children) {
            ASTNode n = normalize(child);
            if (n != null) normalizedChildren.add(n);
        }
        node.children.clear();
        node.children.addAll(normalizedChildren);

        if ("variable".equals(node.kind)) {
            node.children.removeIf(child ->
                    "indexList".equals(child.kind) && child.children.isEmpty()
            );
        }

        if (Arrays.asList("varDecl", "fparam").contains(node.kind)) {
            node.children.removeIf(child ->
                    "arrayList".equals(child.kind) && child.children.isEmpty()
            );
        }

        if (Arrays.asList("expr", "factor", "statement", "memberDecl", "scopeSpec").contains(node.kind)
                && node.value == null && node.children.size() == 1) {
            return node.children.get(0);
        }

        if ("term".equals(node.kind)) {
            return foldTerm(node);
        }
        if ("arithExpr".equals(node.kind)) {
            return foldArith(node);
        }

        return node;
    }

    private static ASTNode foldTerm(ASTNode termNode) {
        if (termNode.children.isEmpty()) return termNode;
        ASTNode current = termNode.children.get(0);
        for (int i = 1; i < termNode.children.size(); i++) {
            ASTNode tail = termNode.children.get(i);
            if (!"multTail".equals(tail.kind) || tail.children.size() < 2) {
                current = attachIfNeeded("term", current, tail);
                continue;
            }
            ASTNode op = tail.children.get(0);
            ASTNode rhs = tail.children.get(1);
            ASTNode opNode = new ASTNode(op.kind, op.value);
            opNode.addChild(current);
            opNode.addChild(rhs);
            current = opNode;
        }
        return current;
    }

    private static ASTNode foldArith(ASTNode arith) {
        if (arith.children.isEmpty()) return arith;
        ASTNode current = arith.children.get(0);
        for (int i = 1; i < arith.children.size(); i++) {
            ASTNode tail = arith.children.get(i);
            if (!"addTail".equals(tail.kind) || tail.children.size() < 2) {
                current = attachIfNeeded("arithExpr", current, tail);
                continue;
            }
            ASTNode op = tail.children.get(0);
            ASTNode rhs = tail.children.get(1);
            ASTNode opNode = new ASTNode(op.kind, op.value);
            opNode.addChild(current);
            opNode.addChild(rhs);
            current = opNode;
        }
        return current;
    }

    private static ASTNode attachIfNeeded(String wrapper, ASTNode left, ASTNode other) {
        ASTNode n = new ASTNode(wrapper);
        n.addChild(left);
        n.addChild(other);
        return n;
    }
}