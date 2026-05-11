import java.util.*;

public class ASTNode {
    private static int NEXT_ID = 1;

    public final int id;
    public final String kind;
    public final String value;
    public final List<ASTNode> children = new ArrayList<>();
    public ASTNode parent = null;

    public int line = -1;
    public int col = -1;

    public String inferredType = null;
    public SymTab symtab = null;
    public SymTabEntry symtabentry = null;

    public ASTNode(String kind) {
        this(kind, null);
    }

    public ASTNode(String kind, String value) {
        this.id = NEXT_ID++;
        this.kind = kind;
        this.value = value;
    }

    public ASTNode addChild(ASTNode child) {
        if (child != null) {
            child.parent = this;
            children.add(child);
        }
        return this;
    }

    public ASTNode addChildren(List<ASTNode> nodes) {
        if (nodes != null) {
            for (ASTNode n : nodes) addChild(n);
        }
        return this;
    }

    public boolean isLeaf() {
        return children.isEmpty();
    }

    public void accept(Visitor visitor) {
        if (visitor == null) return;
        visitor.enter(this);
        for (ASTNode child : children) {
            if (child != null) child.accept(visitor);
        }
        visitor.exit(this);
    }

    public ASTNode withSource(Token tok) {
        if (tok != null) {
            this.line = tok.getLine();
            this.col = tok.getCol();
        }
        return this;
    }

    public String sourceString() {
        return line > 0 ? ("line " + line + ", col " + col) : "unknown location";
    }
}
