public enum TokenType {
    // Basic
    ID("id"),
    INTNUM("intnum"),
    FLOATNUM("floatnum"),

    // Comments
    INLINECMT("inlinecmt"),
    BLOCKCMT("blockcmt"),

    // Keywords
    IF("if"), THEN("then"), ELSE("else"), WHILE("while"), DO("do"), END("end"),
    READ("read"), WRITE("write"),
    CLASS("class"), INHERITS("inherits"),
    PUBLIC("public"), PRIVATE("private"),
    RETURN("return"),
    INTEGER("integer"), FLOAT("float"), VOID("void"),
    MAIN("main"), AND("and"), OR("or"), NOT("not"), LOCAL("local"),

    // Operators & punctuation
    EQ("eq"), NOTEQ("noteq"), LT("lt"), GT("gt"), LEQ("leq"), GEQ("geq"),
    ASSIGN("assign"),
    PLUS("plus"), MINUS("minus"), MULT("mult"), DIV("div"),

    OPENPAR("openpar"), CLOSEPAR("closepar"),
    OPENCUBR("opencubr"), CLOSECUBR("closecubr"),
    OPENSQBR("opensqbr"), CLOSESQBR("closesqbr"),

    SEMI("semi"), COMMA("comma"), DOT("dot"), COLON("colon"), COLONCOLON("coloncolon"),

    // End / errors
    EOF("eof"),
    INVALID_CHAR("invalidchar"),
    INVALID_ID("invalidid"),
    INVALID_NUM("invalidnum"),
    UNCLOSED_COMMENT("unclosedcomment");

    private final String outName;

    TokenType(String outName) {
        this.outName = outName;
    }

    public String outName() {
        return outName;
    }
}
