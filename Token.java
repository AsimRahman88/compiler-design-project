public class Token {
    private final TokenType type;
    private final String lexeme;
    private final int line;
    private final int col;

    public Token(TokenType type, String lexeme, int line, int col) {
        this.type = type;
        this.lexeme = lexeme;
        this.line = line;
        this.col = col;
    }

    public TokenType getType() { return type; }
    public String getLexeme() { return lexeme; }
    public int getLine() { return line; }
    public int getCol() { return col; }

    public boolean isComment() {
        return type == TokenType.INLINECMT || type == TokenType.BLOCKCMT;
    }

    public String toFlaciString() {
        switch (type) {
            case ID: return "id";
            case INTNUM: return "intnum";
            case FLOATNUM: return "floatnum";
            default: return type.outName(); // keywords/operators/punct
        }
    }

    public boolean isError() {
        return type == TokenType.INVALID_CHAR
                || type == TokenType.INVALID_ID
                || type == TokenType.INVALID_NUM
                || type == TokenType.UNCLOSED_COMMENT;
    }

    public String toTokensFileString() {
        return "[" + type.outName() + ", " + escapeForTokens(lexeme) + ", " + line + "]";
    }

    public String toErrorString() {
        String label;
        switch (type) {
            case INVALID_CHAR: label = "Invalid character"; break;
            case INVALID_ID: label = "Invalid identifier"; break;
            case INVALID_NUM: label = "Invalid number"; break;
            case UNCLOSED_COMMENT: label = "Unclosed comment"; break;
            default: label = "Lexical error";
        }
        return "Lexical error: " + label + ": \"" + escapeForErrors(lexeme) + "\": line " + line + ".";
    }

    private String escapeForTokens(String s) {
        return s
                .replace("\r", "")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }

    private String escapeForErrors(String s) {
        return escapeForTokens(s);
    }
}
