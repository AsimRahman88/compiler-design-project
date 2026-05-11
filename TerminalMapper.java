import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

public final class TerminalMapper {
    private static final Map<TokenType, String> MAP = new HashMap<>();

    static {
        // identifiers / literals
        MAP.put(TokenType.ID, "id");
        MAP.put(TokenType.INTNUM, "intnum");
        MAP.put(TokenType.FLOATNUM, "floatnum");

        // keywords
        MAP.put(TokenType.CLASS, "class");
        MAP.put(TokenType.INHERITS, "inherits");
        MAP.put(TokenType.PUBLIC, "public");
        MAP.put(TokenType.PRIVATE, "private");
        MAP.put(TokenType.MAIN, "main");
        MAP.put(TokenType.LOCAL, "local");
        MAP.put(TokenType.DO, "do");
        MAP.put(TokenType.END, "end");
        MAP.put(TokenType.IF, "if");
        MAP.put(TokenType.THEN, "then");
        MAP.put(TokenType.ELSE, "else");
        MAP.put(TokenType.WHILE, "while");
        MAP.put(TokenType.READ, "read");
        MAP.put(TokenType.WRITE, "write");
        MAP.put(TokenType.RETURN, "return");
        MAP.put(TokenType.INTEGER, "integer");
        MAP.put(TokenType.FLOAT, "float");
        MAP.put(TokenType.VOID, "void");
        MAP.put(TokenType.AND, "and");
        MAP.put(TokenType.OR, "or");
        MAP.put(TokenType.NOT, "not");

        // relational operators
        MAP.put(TokenType.EQ, "eq");
        MAP.put(TokenType.LT, "lt");
        MAP.put(TokenType.GT, "gt");
        MAP.put(TokenType.LEQ, "leq");
        MAP.put(TokenType.GEQ, "geq");
        MAP.put(TokenType.NOTEQ, "neq");

        // arithmetic operators
        MAP.put(TokenType.PLUS, "plus");
        MAP.put(TokenType.MINUS, "minus");
        MAP.put(TokenType.MULT, "mult");
        MAP.put(TokenType.DIV, "div");

        // punctuation
        MAP.put(TokenType.OPENPAR, "lpar");
        MAP.put(TokenType.CLOSEPAR, "rpar");
        MAP.put(TokenType.OPENCUBR, "lcurbr");
        MAP.put(TokenType.CLOSECUBR, "rcurbr");
        MAP.put(TokenType.OPENSQBR, "lsqbr");
        MAP.put(TokenType.CLOSESQBR, "rsqbr");

        MAP.put(TokenType.SEMI, "semi");
        MAP.put(TokenType.COMMA, "comma");
        MAP.put(TokenType.DOT, "dot");
        MAP.put(TokenType.COLON, "colon");

        // scope resolution
        MAP.put(TokenType.COLONCOLON, "sr");

        // assignment
        MAP.put(TokenType.ASSIGN, "equal");

        // EOF
        MAP.put(TokenType.EOF, "$");
    }

    public static String toTerminal(Token tok) {
        // In the parsing algorithm, a = nextToken() must always yield *some* terminal symbol.
        // If the token type is unmapped (like lexical error tokens), fall back to the lexeme/type
        // so the parser can report/recover.
        if (tok == null) return "$";
        String mapped = MAP.get(tok.getType());
        if (mapped != null) return mapped;

        String lex = tok.getLexeme();
        if (lex != null && !lex.isEmpty()) return lex;
        return tok.getType().name().toLowerCase(Locale.ROOT);
    }

    private TerminalMapper() {}
}