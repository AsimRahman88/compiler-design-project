import java.io.*;
import java.util.*;

/**
 * Table-driven predictive parser (LL(1)) with panic-mode error recovery
 * and syntax-directed translation for AST generation.
 * semantic actions A1-A147 are pushed from a hard-coded actionized grammar map
 */
public class LL1Parser {
    private final Lexer lexer;
    private Token lookahead;
    private String lookaheadTerm;
    private Token lastMatchedToken;

    private final BufferedWriter derivWriter;
    private final BufferedWriter errWriter;

    private boolean success = true;
    private final List<String> sentential = new ArrayList<>();
    private final Deque<Object> semanticStack = new ArrayDeque<>();
    private ASTNode astRoot;

    public LL1Parser(Reader reader, Writer derivOut, Writer errOut) throws IOException {
        this.lexer = new Lexer(new BufferedReader(reader));
        this.derivWriter = new BufferedWriter(derivOut);
        this.errWriter = new BufferedWriter(errOut);
    }

    public boolean parse() throws IOException {
        Deque<String> stack = new ArrayDeque<>();
        stack.push(ParseTableData.EOF);
        stack.push("START");

        sentential.clear();
        sentential.add("START");
        writeDerivationLine();

        success = true;
        semanticStack.clear();
        astRoot = null;
        lastMatchedToken = null;

        advance();

        try {
            while (!stack.isEmpty() && !ParseTableData.EOF.equals(stack.peek())) {
                String x = stack.peek();

                if (isAction(x)) {
                    stack.pop(); //if the top of the stack is a semantic action, pop it from the stack
                    try {
                        SemanticActions.execute(x, semanticStack, lastMatchedToken); // execute semantic action x with the semantic stack and the last matched terminal
                    } catch (IllegalStateException e) {
                        success = false;
                        reportError("AST construction error: " + e.getMessage());
                        break;
                    }
                    continue;
                }

                if (isTerminal(x)) {
                    if (x.equals(lookaheadTerm)) {
                        stack.pop(); // if top of the stack is a terminal and it matches the next token, we pop from the stack
                        lastMatchedToken = lookahead;
                        advance(); // and go to the next token
                    } else {
                        success = false;
                        skipError(stack); // if top of stack is terminal and dosen't match next token, error recovery
                    }
                } else {
                    String[] rhs = ParseTableData.getProd(x, lookaheadTerm); // if top of the stack is not terminal, then we get rhs with parsing table
                    if (rhs != null) {
                        stack.pop(); // pop from stack
                        String[] actionized = ActionizedGrammarData.getProd(x, lookaheadTerm);
                        inverseRHSMultiplePush(stack, actionized != null ? actionized : rhs); // push rhs into stack in reverse order

                        applyLeftmostProduction(x, rhs); // remove top of stack in sentential and replace it with rhs
                        writeDerivationLine(); // add sentential into .outderivation file
                    } else {
                        success = false;
                        skipError(stack); // if top of the stack is not terminal and we dont have rhs in parsing table, then error recovery
                    }
                }
            }

            if (!ParseTableData.EOF.equals(lookaheadTerm)) {
                success = false;
                reportError(String.format(
                        "Syntax error at line %d, col %d: extra input starting at '%s'.",
                        safeLine(), safeCol(), displayLookahead()
                ));
            }

            try {
                finalizeAst();
            } catch (IllegalStateException e) {
                astRoot = null;
                reportError("AST finalization error: " + e.getMessage());
            }

            return success;
        } finally {
            derivWriter.flush();
            errWriter.flush();
        }
    }

    public ASTNode getAstRoot() {
        return astRoot;
    }

    private static boolean isAction(String sym) {
        return sym != null && sym.matches("A\\d+");
    }

    private void finalizeAst() {
        List<ASTNode> nodes = new ArrayList<>();

        for (Object obj : semanticStack) {
            if (obj instanceof ASTNode) {
                nodes.add((ASTNode) obj);
            }
        }

        if (nodes.isEmpty()) {
            astRoot = null;
            return;
        }

        if (nodes.size() == 1) {
            astRoot = ASTTransforms.normalize(nodes.get(0));
            return;
        }

        ASTNode partial = new ASTNode("PartialAST");
        for (ASTNode node : nodes) {
            partial.addChild(node);
        }
        astRoot = ASTTransforms.normalize(partial);
    }

    private void skipError(Deque<String> stack) throws IOException {
        if (stack.isEmpty()) return;

        String aTop = stack.peek();

        if (isAction(aTop)) {
            stack.pop(); // if top of stack is semantic action, we pop
            return;
        }

        if (isTerminal(aTop)) {
            reportError(String.format(
                    "Syntax error at line %d, col %d: expected '%s' but found '%s'.",
                    safeLine(), safeCol(), aTop, displayLookahead()
            ));
        } else {
            reportError(String.format(
                    "Syntax error at line %d, col %d: unexpected '%s' while parsing <%s>.",
                    safeLine(), safeCol(), displayLookahead(), aTop
            ));
        }

        Set<String> first = firstOf(aTop); // first set of top of stack
        Set<String> follow = followOf(aTop); // follow set of top of stack
        boolean epsInFirst = first.contains(ParseTableData.EPSILON) || ParseTableData.NULLABLE.contains(aTop); // first set has epsilon or top of stack is nullable

        if (ParseTableData.EOF.equals(lookaheadTerm) || follow.contains(lookaheadTerm)) {
            stack.pop(); // if next token is $ or follow set has next token, we pop from stack
            if (!isTerminal(aTop) && !isAction(aTop)) {
                applyLeftmostProduction(aTop, new String[]{}); // if top of stack is not terminal or semantic action, then remove top of stack in sentential and replace it with empty
                writeDerivationLine(); // write to outderivation file
            }
            return;
        }

        while (!ParseTableData.EOF.equals(lookaheadTerm)) {
            boolean resumeByFirst = first.contains(lookaheadTerm);
            boolean resumeByEpsFollow = epsInFirst && follow.contains(lookaheadTerm);
            if (resumeByFirst || resumeByEpsFollow) return;
            advance(); // while next token is not $, if first set contains next token or (first set has epsilon or top of stack is nullable) or follow set has next token, then go to the next token
        }

        if (!stack.isEmpty()) {
            String popped = stack.pop(); // if stack is not empty, pop
            if (!isTerminal(popped) && !isAction(popped)) {
                applyLeftmostProduction(popped, new String[]{}); // if the popped token is not a terminal or action, then remove popped token in sentential and replace it with empty
                writeDerivationLine(); // write to the outderivation
            }
        }
    }

    private void inverseRHSMultiplePush(Deque<String> stack, String[] rhs) {
        if (rhs == null || rhs.length == 0) return;
        for (int i = rhs.length - 1; i >= 0; i--) {
            String sym = rhs[i];
            if (sym == null || sym.isEmpty()) continue;
            if (ParseTableData.EPSILON.equals(sym)) continue;
            stack.push(sym);
        }
    }

    private void applyLeftmostProduction(String nt, String[] rhs) {
        int idx = sentential.indexOf(nt);
        if (idx < 0) return;
        sentential.remove(idx);
        if (rhs == null || rhs.length == 0) return;
        for (int i = rhs.length - 1; i >= 0; i--) {
            String sym = rhs[i];
            if (sym == null || sym.isEmpty()) continue;
            if (ParseTableData.EPSILON.equals(sym)) continue;
            sentential.add(idx, sym);
        }
    }

    private void writeDerivationLine() throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sentential.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(sentential.get(i));
        }
        derivWriter.write(sb.toString());
        derivWriter.newLine();
    }

    private void reportError(String msg) throws IOException {
        errWriter.write(msg);
        errWriter.newLine();
    }

    private void advance() throws IOException {
        Token t;
        do {
            t = lexer.nextToken();
            if (t == null) break;
        } while (t.isComment());

        if (t == null) {
            lookahead = new Token(TokenType.EOF, "$", -1, -1);
        } else {
            lookahead = t;
        }

        String mapped = TerminalMapper.toTerminal(lookahead);

        if (mapped == null || (!ParseTableData.TERMINALS.contains(mapped) && !ParseTableData.EOF.equals(mapped))) {
            success = false;
            reportError(String.format(
                    "Lexical/unknown token at line %d, col %d: '%s' (type=%s).",
                    safeLine(), safeCol(), lookahead.getLexeme(), lookahead.getType()
            ));
            lookaheadTerm = "__INVALID__";
        } else {
            lookaheadTerm = mapped;
        }
    }

    private boolean isTerminal(String sym) {
        return ParseTableData.TERMINALS.contains(sym) || ParseTableData.EOF.equals(sym);
    }

    private Set<String> firstOf(String sym) {
        if (isTerminal(sym)) return Collections.singleton(sym);
        return ParseTableData.FIRST.getOrDefault(sym, Collections.emptySet());
    }

    private Set<String> followOf(String sym) {
        if (isTerminal(sym)) return Collections.emptySet();
        return ParseTableData.FOLLOW.getOrDefault(sym, Collections.emptySet());
    }

    private int safeLine() { return lookahead == null ? -1 : lookahead.getLine(); }
    private int safeCol() { return lookahead == null ? -1 : lookahead.getCol(); }

    private String displayLookahead() {
        if (lookahead == null) return ParseTableData.EOF;
        String term = TerminalMapper.toTerminal(lookahead);
        return "LEX=" + lookahead.getLexeme() + ", TERM=" + term;
    }
}
