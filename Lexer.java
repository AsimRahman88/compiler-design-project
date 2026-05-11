import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

public class Lexer {
    private final String input;
    private int i = 0;
    private int line = 1;
    private int col = 1;

    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();
    static {
        KEYWORDS.put("if", TokenType.IF);
        KEYWORDS.put("then", TokenType.THEN);
        KEYWORDS.put("else", TokenType.ELSE);
        KEYWORDS.put("while", TokenType.WHILE);
        KEYWORDS.put("do", TokenType.DO);
        KEYWORDS.put("end", TokenType.END);
        KEYWORDS.put("read", TokenType.READ);
        KEYWORDS.put("write", TokenType.WRITE);
        KEYWORDS.put("class", TokenType.CLASS);
        KEYWORDS.put("inherits", TokenType.INHERITS);
        KEYWORDS.put("public", TokenType.PUBLIC);
        KEYWORDS.put("private", TokenType.PRIVATE);
        KEYWORDS.put("return", TokenType.RETURN);
        KEYWORDS.put("integer", TokenType.INTEGER);
        KEYWORDS.put("float", TokenType.FLOAT);
        KEYWORDS.put("void", TokenType.VOID);
        KEYWORDS.put("main", TokenType.MAIN);
        KEYWORDS.put("and", TokenType.AND);
        KEYWORDS.put("or", TokenType.OR);
        KEYWORDS.put("not", TokenType.NOT);
        KEYWORDS.put("local", TokenType.LOCAL);
    }

    public Lexer(Reader reader) throws IOException {
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[4096];
        int n;
        while ((n = reader.read(buf)) != -1) sb.append(buf, 0, n);
        this.input = sb.toString().replace("\r\n", "\n").replace("\r", "\n");
    }

    public Token nextToken() {
        skipWhitespace();

        if (eof()) return null;

        int startLine = line;
        int startCol = col;

        char c = peek();

        // Comments
        if (c == '/') {
            if (peekNext('/')) return scanInlineComment(startLine, startCol);
            if (peekNext('*')) return scanBlockComment(startLine, startCol);
        }

        // Invalid identifiers starting with underscore
        if (c == '_') {
            return scanInvalidUnderscoreId(startLine, startCol);
        }


        // Identifiers/keywords
        if (isLetter(c)) {
            return scanIdOrKeyword(startLine, startCol);
        }

        // Numbers
        if (isDigit(c)) {
            return scanNumber(startLine, startCol);
        }

        // Everything else (operators/punct/invalid char)
        return scanSymbol(startLine, startCol);
    }

    private Token scanInlineComment(int startLine, int startCol) {
        consume(); consume(); // "//"
        StringBuilder lex = new StringBuilder("//");
        while (!eof() && peek() != '\n') {
            lex.append(consume());
        }
        return new Token(TokenType.INLINECMT, lex.toString(), startLine, startCol);
    }

    private Token scanBlockComment(int startLine, int startCol) {
        consume(); consume(); // "/*"
        StringBuilder lex = new StringBuilder("/*");

        while (!eof()) {
            char ch = consume();
            lex.append(ch);

            if (ch == '*' && !eof() && peek() == '/') {
                lex.append(consume()); // "/"
                return new Token(TokenType.BLOCKCMT, lex.toString(), startLine, startCol);
            }
        }

        return new Token(TokenType.UNCLOSED_COMMENT, lex.toString(), startLine, startCol);
    }

    private Token scanInvalidUnderscoreId(int startLine, int startCol) {
        // Consume the first underscore
        StringBuilder lex = new StringBuilder();
        lex.append(consume()); // _

        if (eof()) {
            return new Token(TokenType.INVALID_ID, lex.toString(), startLine, startCol);
        }

        char next = peek();

        // Case A: _ followed by a LETTER  -> one invalid identifier token: _abc1
        if (isLetter(next)) {
            while (!eof() && isAlphanum(peek())) {
                lex.append(consume());
            }
            return new Token(TokenType.INVALID_ID, lex.toString(), startLine, startCol);
        }

        // Case B: _ followed by a DIGIT (or anything else) -> split: _a1bc -> [Invalid identifier:_][integer:1][id:abc]
        return new Token(TokenType.INVALID_ID, lex.toString(), startLine, startCol);
    }

    private Token scanIdOrKeyword(int startLine, int startCol) {
        StringBuilder lex = new StringBuilder();
        lex.append(consume());
        while (!eof() && isAlphanum(peek())) lex.append(consume());

        String word = lex.toString();
        TokenType kw = KEYWORDS.get(word);
        if (kw != null) return new Token(kw, word, startLine, startCol);
        return new Token(TokenType.ID, word, startLine, startCol);
    }

    private Token scanNumber(int startLine, int startCol) {
        // integer ::= nonzero digit* | 0
        // float ::= integer fraction [e[+|-] integer]
        // fraction ::= .digit* nonzero | .0

        StringBuilder lex = new StringBuilder();

        // integer part
        if (peek() == '0') {
            // leading zeros split (no invalidnum)
            lex.append(consume());
            if (!eof() && isDigit(peek())) {
                return new Token(TokenType.INTNUM, lex.toString(), startLine, startCol);
            }
        } else {
            lex.append(consume());
            while (!eof() && isDigit(peek())) lex.append(consume());
        }

        // float
        if (!eof() && peek() == '.') {
            StringBuilder fraction = new StringBuilder();
            fraction.append(consume()); // '.'

            if (eof() || !isDigit(peek())) {
                lex.append(fraction);
                return new Token(TokenType.INVALID_NUM, lex.toString(), startLine, startCol);
            }

            StringBuilder digits = new StringBuilder();
            while (!eof() && isDigit(peek())) digits.append(consume());
            String digitsStr = digits.toString();

            if (digitsStr.equals("0")) {
                lex.append(fraction).append(digits);
            } else {
                int lastNonZero = -1;
                for (int k = digitsStr.length() - 1; k >= 0; k--) {
                    if (isNonZero(digitsStr.charAt(k))) { lastNonZero = k; break; }
                }

                if (lastNonZero == digitsStr.length() - 1) {
                    lex.append(fraction).append(digits);
                } else if (lastNonZero >= 0) {
                    int zerosToPushBack = digitsStr.length() - 1 - lastNonZero;
                    unconsume(zerosToPushBack);
                    String kept = digitsStr.substring(0, lastNonZero + 1);
                    lex.append(fraction).append(kept);
                } else {
                    int zerosToPushBack = Math.max(0, digitsStr.length() - 1);
                    if (zerosToPushBack > 0) unconsume(zerosToPushBack);
                    lex.append(fraction).append('0');
                }
            }

            // optional exponent
            if (!eof() && (peek() == 'e' || peek() == 'E')) {
                StringBuilder exp = new StringBuilder();
                exp.append(consume());

                if (!eof() && (peek() == '+' || peek() == '-')) exp.append(consume());

                if (eof() || !isDigit(peek())) {
                    lex.append(exp);
                    return new Token(TokenType.INVALID_NUM, lex.toString(), startLine, startCol);
                }

                if (peek() == '0') {
                    exp.append(consume());
                    if (!eof() && isDigit(peek())) {
                        lex.append(exp);
                        return new Token(TokenType.FLOATNUM, lex.toString(), startLine, startCol);
                    }
                } else {
                    exp.append(consume());
                    while (!eof() && isDigit(peek())) exp.append(consume());
                }

                lex.append(exp);
            }

            return new Token(TokenType.FLOATNUM, lex.toString(), startLine, startCol);
        }

        return new Token(TokenType.INTNUM, lex.toString(), startLine, startCol);
    }

    private Token scanSymbol(int startLine, int startCol) {
        char c = peek();

        if (c == '=' && peekNext('=')) { consume(); consume(); return new Token(TokenType.EQ, "==", startLine, startCol); }
        if (c == '<' && peekNext('>')) { consume(); consume(); return new Token(TokenType.NOTEQ, "<>", startLine, startCol); }
        if (c == '<' && peekNext('=')) { consume(); consume(); return new Token(TokenType.LEQ, "<=", startLine, startCol); }
        if (c == '>' && peekNext('=')) { consume(); consume(); return new Token(TokenType.GEQ, ">=", startLine, startCol); }
        if (c == ':' && peekNext(':')) { consume(); consume(); return new Token(TokenType.COLONCOLON, "::", startLine, startCol); }

        switch (c) {
            case '<': consume(); return new Token(TokenType.LT, "<", startLine, startCol);
            case '>': consume(); return new Token(TokenType.GT, ">", startLine, startCol);
            case '=': consume(); return new Token(TokenType.ASSIGN, "=", startLine, startCol);
            case '+': consume(); return new Token(TokenType.PLUS, "+", startLine, startCol);
            case '-': consume(); return new Token(TokenType.MINUS, "-", startLine, startCol);
            case '*': consume(); return new Token(TokenType.MULT, "*", startLine, startCol);
            case '/': consume(); return new Token(TokenType.DIV, "/", startLine, startCol);

            case '(': consume(); return new Token(TokenType.OPENPAR, "(", startLine, startCol);
            case ')': consume(); return new Token(TokenType.CLOSEPAR, ")", startLine, startCol);
            case '{': consume(); return new Token(TokenType.OPENCUBR, "{", startLine, startCol);
            case '}': consume(); return new Token(TokenType.CLOSECUBR, "}", startLine, startCol);
            case '[': consume(); return new Token(TokenType.OPENSQBR, "[", startLine, startCol);
            case ']': consume(); return new Token(TokenType.CLOSESQBR, "]", startLine, startCol);

            case ';': consume(); return new Token(TokenType.SEMI, ";", startLine, startCol);
            case ',': consume(); return new Token(TokenType.COMMA, ",", startLine, startCol);
            case '.': consume(); return new Token(TokenType.DOT, ".", startLine, startCol);
            case ':': consume(); return new Token(TokenType.COLON, ":", startLine, startCol);

            default:
                consume();
                return new Token(TokenType.INVALID_CHAR, String.valueOf(c), startLine, startCol);
        }
    }

    private void skipWhitespace() {
        while (!eof()) {
            char c = peek();
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n') consume();
            else break;
        }
    }

    // push back chars (only used for digits on same line)
    private void unconsume(int count) {
        if (count <= 0) return;
        i -= count;
        col -= count;
        if (i < 0) i = 0;
        if (col < 1) col = 1;
    }

    private boolean eof() { return i >= input.length(); }
    private char peek() { return input.charAt(i); }
    private boolean peekNext(char expected) {
        return (i + 1) < input.length() && input.charAt(i + 1) == expected;
    }

    private char consume() {
        char c = input.charAt(i++);
        if (c == '\n') { line++; col = 1; }
        else col++;
        return c;
    }

    private boolean isLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }
    private boolean isDigit(char c) { return (c >= '0' && c <= '9'); }
    private boolean isNonZero(char c) { return (c >= '1' && c <= '9'); }
    private boolean isAlphanum(char c) { return isLetter(c) || isDigit(c) || c == '_'; }
}
