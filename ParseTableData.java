import java.util.*;

/**
 * from COMP442_LL1.xlsx (found in the submission).
 * Contains:
 *  - PARSE_TABLE: (NonTerminal, Terminal) -> RHS symbols (epsilon = empty RHS)
 *  - FIRST / FOLLOW sets (for panic-mode error recovery)
 */
public final class ParseTableData {
    public static final String EPSILON = "&epsilon";
    public static final String EOF = "$";

    /** Terminals as used in the LL(1) table header (includes $). */
    public static final Set<String> TERMINALS = Collections.unmodifiableSet(setOf(
            "$", "and", "class", "colon", "comma", "div", "do", "dot", "else", "end", "eq", "equal", "float", "floatnum", "geq", "gt", "id", "if", "inherits", "integer", "intnum", "lcurbr", "leq", "local", "lpar", "lsqbr", "lt", "main", "minus", "mult", "neq", "not", "or", "plus", "private", "public", "rcurbr", "read", "return", "rpar", "rsqbr", "semi", "sr", "then", "void", "while", "write"
    ));

    /** Nonterminals as used in the LL(1) table left column. */
    public static final Set<String> NONTERMINALS = Collections.unmodifiableSet(setOf(
            "ADDOP", "APARAMS", "APARAMSTAIL", "ARITHEXPR", "ARRAYSIZE", "ARRAYSIZE2", "ASSIGNOP", "CLASSDECL", "EXPR", "EXPR2", "FACTOR", "FACTORID", "FACTORIDNEXT", "FACTORIDTAIL", "FPARAMS", "FPARAMSTAIL", "FUNCBODY", "FUNCDEF", "FUNCHEAD", "FUNCHEAD1", "FUNCRET", "INDICE", "MEMBERDECL", "MEMBERDECLID", "MULTOP", "OPTCLASSDECL2", "OPTFUNCBODY0", "PROG", "RELEXPR", "RELOP", "REPTAPARAMS1", "REPTCLASSDECL4", "REPTFPARAMS2", "REPTFPARAMS3", "REPTFPARAMSTAIL3", "REPTFUNCBODY2", "REPTIDNEST1", "REPTOPTCLASSDECL22", "REPTOPTFUNCBODY01", "REPTPROG0", "REPTPROG1", "REPTSTATBLOCK1", "REPTVARDECL2", "REPTVARIABLE2", "RIGHTRECARITHEXPR", "RIGHTRECTERM", "SIGN", "START", "STATBLOCK", "STATEMENT", "STATEMENTID", "STATEMENTID1", "STATEMENTIDCALLTAIL", "STATEMENTIDVARTAIL", "TERM", "TYPE", "VARDECL", "VARDOTTAIL", "VARIABLE", "VARSEGTAIL", "VISIBILITY"
    ));

    /** FIRST and FOLLOW sets (terminals only). */
    public static final Map<String, Set<String>> FIRST = new HashMap<>();
    public static final Map<String, Set<String>> FOLLOW = new HashMap<>();
    public static final Set<String> NULLABLE = new HashSet<>();

    /** Parse table */
    public static final Map<String, String[]> PARSE_TABLE = new HashMap<>();

    static {
        // FIRST
        FIRST.put("ADDOP", setOf("minus", "or", "plus"));
        FIRST.put("APARAMS", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FIRST.put("APARAMSTAIL", setOf("comma"));
        FIRST.put("ARITHEXPR", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FIRST.put("ARRAYSIZE", setOf("lsqbr"));
        FIRST.put("ARRAYSIZE2", setOf("intnum", "rsqbr"));
        FIRST.put("ASSIGNOP", setOf("equal"));
        FIRST.put("CLASSDECL", setOf("class"));
        FIRST.put("EXPR", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FIRST.put("EXPR2", setOf("eq", "geq", "gt", "leq", "lt", "neq"));
        FIRST.put("FACTOR", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FIRST.put("FACTORID", setOf("id"));
        FIRST.put("FACTORIDNEXT", setOf("dot"));
        FIRST.put("FACTORIDTAIL", setOf("dot", "lpar", "lsqbr"));
        FIRST.put("FPARAMS", setOf("float", "id", "integer"));
        FIRST.put("FPARAMSTAIL", setOf("comma"));
        FIRST.put("FUNCBODY", setOf("do", "local"));
        FIRST.put("FUNCDEF", setOf("id"));
        FIRST.put("FUNCHEAD", setOf("id"));
        FIRST.put("FUNCHEAD1", setOf("sr"));
        FIRST.put("FUNCRET", setOf("float", "id", "integer", "void"));
        FIRST.put("INDICE", setOf("lsqbr"));
        FIRST.put("MEMBERDECL", setOf("float", "id", "integer"));
        FIRST.put("MEMBERDECLID", setOf("id", "lpar"));
        FIRST.put("MULTOP", setOf("and", "div", "mult"));
        FIRST.put("OPTCLASSDECL2", setOf("inherits"));
        FIRST.put("OPTFUNCBODY0", setOf("local"));
        FIRST.put("PROG", setOf("class", "id", "main"));
        FIRST.put("RELEXPR", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FIRST.put("RELOP", setOf("eq", "geq", "gt", "leq", "lt", "neq"));
        FIRST.put("REPTAPARAMS1", setOf("comma"));
        FIRST.put("REPTCLASSDECL4", setOf("private", "public"));
        FIRST.put("REPTFPARAMS2", setOf("lsqbr"));
        FIRST.put("REPTFPARAMS3", setOf("comma"));
        FIRST.put("REPTFPARAMSTAIL3", setOf("lsqbr"));
        FIRST.put("REPTFUNCBODY2", setOf("id", "if", "read", "return", "while", "write"));
        FIRST.put("REPTIDNEST1", setOf("lsqbr"));
        FIRST.put("REPTOPTCLASSDECL22", setOf("comma"));
        FIRST.put("REPTOPTFUNCBODY01", setOf("float", "id", "integer"));
        FIRST.put("REPTPROG0", setOf("class"));
        FIRST.put("REPTPROG1", setOf("id"));
        FIRST.put("REPTSTATBLOCK1", setOf("id", "if", "read", "return", "while", "write"));
        FIRST.put("REPTVARDECL2", setOf("lsqbr"));
        FIRST.put("REPTVARIABLE2", setOf("lsqbr"));
        FIRST.put("RIGHTRECARITHEXPR", setOf("minus", "or", "plus"));
        FIRST.put("RIGHTRECTERM", setOf("and", "div", "mult"));
        FIRST.put("SIGN", setOf("minus", "plus"));
        FIRST.put("START", setOf("class", "id", "main"));
        FIRST.put("STATBLOCK", setOf("do", "id", "if", "read", "return", "while", "write"));
        FIRST.put("STATEMENT", setOf("id", "if", "read", "return", "while", "write"));
        FIRST.put("STATEMENTID", setOf("id"));
        FIRST.put("STATEMENTID1", setOf("dot", "equal", "lpar", "lsqbr"));
        FIRST.put("STATEMENTIDCALLTAIL", setOf("dot"));
        FIRST.put("STATEMENTIDVARTAIL", setOf("dot", "equal"));
        FIRST.put("TERM", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FIRST.put("TYPE", setOf("float", "id", "integer"));
        FIRST.put("VARDECL", setOf("float", "id", "integer"));
        FIRST.put("VARDOTTAIL", setOf("dot"));
        FIRST.put("VARIABLE", setOf("id"));
        FIRST.put("VARSEGTAIL", setOf("dot", "lpar", "lsqbr"));
        FIRST.put("VISIBILITY", setOf("private", "public"));

        // FOLLOW
        FOLLOW.put("ADDOP", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FOLLOW.put("APARAMS", setOf("rpar"));
        FOLLOW.put("APARAMSTAIL", setOf("comma", "rpar"));
        FOLLOW.put("ARITHEXPR", setOf("comma", "eq", "geq", "gt", "leq", "lt", "neq", "rpar", "rsqbr", "semi"));
        FOLLOW.put("ARRAYSIZE", setOf("comma", "lsqbr", "rpar", "semi"));
        FOLLOW.put("ARRAYSIZE2", setOf("comma", "lsqbr", "rpar", "semi"));
        FOLLOW.put("ASSIGNOP", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FOLLOW.put("CLASSDECL", setOf("class", "id", "main"));
        FOLLOW.put("EXPR", setOf("comma", "rpar", "semi"));
        FOLLOW.put("EXPR2", setOf("comma", "rpar", "semi"));
        FOLLOW.put("FACTOR", setOf("and", "comma", "div", "eq", "geq", "gt", "leq", "lt", "minus", "mult", "neq", "or", "plus", "rpar", "rsqbr", "semi"));
        FOLLOW.put("FACTORID", setOf("and", "comma", "div", "eq", "geq", "gt", "leq", "lt", "minus", "mult", "neq", "or", "plus", "rpar", "rsqbr", "semi"));
        FOLLOW.put("FACTORIDNEXT", setOf("and", "comma", "div", "eq", "geq", "gt", "leq", "lt", "minus", "mult", "neq", "or", "plus", "rpar", "rsqbr", "semi"));
        FOLLOW.put("FACTORIDTAIL", setOf("and", "comma", "div", "eq", "geq", "gt", "leq", "lt", "minus", "mult", "neq", "or", "plus", "rpar", "rsqbr", "semi"));
        FOLLOW.put("FPARAMS", setOf("rpar"));
        FOLLOW.put("FPARAMSTAIL", setOf("comma", "rpar"));
        FOLLOW.put("FUNCBODY", setOf("id", "main"));
        FOLLOW.put("FUNCDEF", setOf("id", "main"));
        FOLLOW.put("FUNCHEAD", setOf("do", "local"));
        FOLLOW.put("FUNCHEAD1", setOf("lpar"));
        FOLLOW.put("FUNCRET", setOf("do", "local", "semi"));
        FOLLOW.put("INDICE", setOf("and", "comma", "div", "dot", "eq", "equal", "geq", "gt", "leq", "lsqbr", "lt", "minus", "mult", "neq", "or", "plus", "rpar", "rsqbr", "semi"));
        FOLLOW.put("MEMBERDECL", setOf("private", "public", "rcurbr"));
        FOLLOW.put("MEMBERDECLID", setOf("private", "public", "rcurbr"));
        FOLLOW.put("MULTOP", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FOLLOW.put("OPTCLASSDECL2", setOf("lcurbr"));
        FOLLOW.put("OPTFUNCBODY0", setOf("do"));
        FOLLOW.put("PROG", setOf());
        FOLLOW.put("RELEXPR", setOf("rpar"));
        FOLLOW.put("RELOP", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FOLLOW.put("REPTAPARAMS1", setOf("rpar"));
        FOLLOW.put("REPTCLASSDECL4", setOf("rcurbr"));
        FOLLOW.put("REPTFPARAMS2", setOf("comma", "rpar"));
        FOLLOW.put("REPTFPARAMS3", setOf("rpar"));
        FOLLOW.put("REPTFPARAMSTAIL3", setOf("comma", "rpar"));
        FOLLOW.put("REPTFUNCBODY2", setOf("end"));
        FOLLOW.put("REPTIDNEST1", setOf("dot", "equal"));
        FOLLOW.put("REPTOPTCLASSDECL22", setOf("lcurbr"));
        FOLLOW.put("REPTOPTFUNCBODY01", setOf("do"));
        FOLLOW.put("REPTPROG0", setOf("id", "main"));
        FOLLOW.put("REPTPROG1", setOf("main"));
        FOLLOW.put("REPTSTATBLOCK1", setOf("end"));
        FOLLOW.put("REPTVARDECL2", setOf("semi"));
        FOLLOW.put("REPTVARIABLE2", setOf("and", "comma", "div", "dot", "eq", "geq", "gt", "leq", "lt", "minus", "mult", "neq", "or", "plus", "rpar", "rsqbr", "semi"));
        FOLLOW.put("RIGHTRECARITHEXPR", setOf("comma", "eq", "geq", "gt", "leq", "lt", "neq", "rpar", "rsqbr", "semi"));
        FOLLOW.put("RIGHTRECTERM", setOf("comma", "eq", "geq", "gt", "leq", "lt", "minus", "neq", "or", "plus", "rpar", "rsqbr", "semi"));
        FOLLOW.put("SIGN", setOf("floatnum", "id", "intnum", "lpar", "minus", "not", "plus"));
        FOLLOW.put("START", setOf());
        FOLLOW.put("STATBLOCK", setOf("else", "semi"));
        FOLLOW.put("STATEMENT", setOf("else", "end", "id", "if", "read", "return", "semi", "while", "write"));
        FOLLOW.put("STATEMENTID", setOf("semi"));
        FOLLOW.put("STATEMENTID1", setOf("semi"));
        FOLLOW.put("STATEMENTIDCALLTAIL", setOf("semi"));
        FOLLOW.put("STATEMENTIDVARTAIL", setOf("semi"));
        FOLLOW.put("TERM", setOf("comma", "eq", "geq", "gt", "leq", "lt", "minus", "neq", "or", "plus", "rpar", "rsqbr", "semi"));
        FOLLOW.put("TYPE", setOf("do", "id", "local", "semi"));
        FOLLOW.put("VARDECL", setOf("do", "float", "id", "integer"));
        FOLLOW.put("VARDOTTAIL", setOf("rpar"));
        FOLLOW.put("VARIABLE", setOf("rpar"));
        FOLLOW.put("VARSEGTAIL", setOf("rpar"));
        FOLLOW.put("VISIBILITY", setOf("float", "id", "integer"));

        // NULLABLE
        NULLABLE.add("APARAMS");
        NULLABLE.add("EXPR2");
        NULLABLE.add("FACTORIDNEXT");
        NULLABLE.add("FACTORIDTAIL");
        NULLABLE.add("FPARAMS");
        NULLABLE.add("FUNCHEAD1");
        NULLABLE.add("OPTCLASSDECL2");
        NULLABLE.add("OPTFUNCBODY0");
        NULLABLE.add("REPTAPARAMS1");
        NULLABLE.add("REPTCLASSDECL4");
        NULLABLE.add("REPTFPARAMS2");
        NULLABLE.add("REPTFPARAMS3");
        NULLABLE.add("REPTFPARAMSTAIL3");
        NULLABLE.add("REPTFUNCBODY2");
        NULLABLE.add("REPTIDNEST1");
        NULLABLE.add("REPTOPTCLASSDECL22");
        NULLABLE.add("REPTOPTFUNCBODY01");
        NULLABLE.add("REPTPROG0");
        NULLABLE.add("REPTPROG1");
        NULLABLE.add("REPTSTATBLOCK1");
        NULLABLE.add("REPTVARDECL2");
        NULLABLE.add("REPTVARIABLE2");
        NULLABLE.add("RIGHTRECARITHEXPR");
        NULLABLE.add("RIGHTRECTERM");
        NULLABLE.add("STATBLOCK");
        NULLABLE.add("STATEMENTIDCALLTAIL");
        NULLABLE.add("VARDOTTAIL");
        NULLABLE.add("VARSEGTAIL");

        // PARSE TABLE (only non-error cells)
        putProd("ADDOP", "minus", new String[]{"minus"});
        putProd("ADDOP", "or", new String[]{"or"});
        putProd("ADDOP", "plus", new String[]{"plus"});
        putProd("APARAMS", "floatnum", new String[]{"EXPR", "REPTAPARAMS1"});
        putProd("APARAMS", "id", new String[]{"EXPR", "REPTAPARAMS1"});
        putProd("APARAMS", "intnum", new String[]{"EXPR", "REPTAPARAMS1"});
        putProd("APARAMS", "lpar", new String[]{"EXPR", "REPTAPARAMS1"});
        putProd("APARAMS", "minus", new String[]{"EXPR", "REPTAPARAMS1"});
        putProd("APARAMS", "not", new String[]{"EXPR", "REPTAPARAMS1"});
        putProd("APARAMS", "plus", new String[]{"EXPR", "REPTAPARAMS1"});
        putProd("APARAMS", "rpar", new String[]{});
        putProd("APARAMSTAIL", "comma", new String[]{"comma", "EXPR"});
        putProd("ARITHEXPR", "floatnum", new String[]{"TERM", "RIGHTRECARITHEXPR"});
        putProd("ARITHEXPR", "id", new String[]{"TERM", "RIGHTRECARITHEXPR"});
        putProd("ARITHEXPR", "intnum", new String[]{"TERM", "RIGHTRECARITHEXPR"});
        putProd("ARITHEXPR", "lpar", new String[]{"TERM", "RIGHTRECARITHEXPR"});
        putProd("ARITHEXPR", "minus", new String[]{"TERM", "RIGHTRECARITHEXPR"});
        putProd("ARITHEXPR", "not", new String[]{"TERM", "RIGHTRECARITHEXPR"});
        putProd("ARITHEXPR", "plus", new String[]{"TERM", "RIGHTRECARITHEXPR"});
        putProd("ARRAYSIZE", "lsqbr", new String[]{"lsqbr", "ARRAYSIZE2"});
        putProd("ARRAYSIZE2", "intnum", new String[]{"intnum", "rsqbr"});
        putProd("ARRAYSIZE2", "rsqbr", new String[]{"rsqbr"});
        putProd("ASSIGNOP", "equal", new String[]{"equal"});
        putProd("CLASSDECL", "class", new String[]{"class", "id", "OPTCLASSDECL2", "lcurbr", "REPTCLASSDECL4", "rcurbr", "semi"});
        putProd("EXPR", "floatnum", new String[]{"ARITHEXPR", "EXPR2"});
        putProd("EXPR", "id", new String[]{"ARITHEXPR", "EXPR2"});
        putProd("EXPR", "intnum", new String[]{"ARITHEXPR", "EXPR2"});
        putProd("EXPR", "lpar", new String[]{"ARITHEXPR", "EXPR2"});
        putProd("EXPR", "minus", new String[]{"ARITHEXPR", "EXPR2"});
        putProd("EXPR", "not", new String[]{"ARITHEXPR", "EXPR2"});
        putProd("EXPR", "plus", new String[]{"ARITHEXPR", "EXPR2"});
        putProd("EXPR2", "comma", new String[]{});
        putProd("EXPR2", "eq", new String[]{"RELOP", "ARITHEXPR"});
        putProd("EXPR2", "geq", new String[]{"RELOP", "ARITHEXPR"});
        putProd("EXPR2", "gt", new String[]{"RELOP", "ARITHEXPR"});
        putProd("EXPR2", "leq", new String[]{"RELOP", "ARITHEXPR"});
        putProd("EXPR2", "lt", new String[]{"RELOP", "ARITHEXPR"});
        putProd("EXPR2", "neq", new String[]{"RELOP", "ARITHEXPR"});
        putProd("EXPR2", "rpar", new String[]{});
        putProd("EXPR2", "semi", new String[]{});
        putProd("FACTOR", "floatnum", new String[]{"floatnum"});
        putProd("FACTOR", "id", new String[]{"FACTORID"});
        putProd("FACTOR", "intnum", new String[]{"intnum"});
        putProd("FACTOR", "lpar", new String[]{"lpar", "ARITHEXPR", "rpar"});
        putProd("FACTOR", "minus", new String[]{"SIGN", "FACTOR"});
        putProd("FACTOR", "not", new String[]{"not", "FACTOR"});
        putProd("FACTOR", "plus", new String[]{"SIGN", "FACTOR"});
        putProd("FACTORID", "id", new String[]{"id", "FACTORIDTAIL"});
        putProd("FACTORIDNEXT", "and", new String[]{});
        putProd("FACTORIDNEXT", "comma", new String[]{});
        putProd("FACTORIDNEXT", "div", new String[]{});
        putProd("FACTORIDNEXT", "dot", new String[]{"dot", "id", "FACTORIDTAIL"});
        putProd("FACTORIDNEXT", "eq", new String[]{});
        putProd("FACTORIDNEXT", "geq", new String[]{});
        putProd("FACTORIDNEXT", "gt", new String[]{});
        putProd("FACTORIDNEXT", "leq", new String[]{});
        putProd("FACTORIDNEXT", "lt", new String[]{});
        putProd("FACTORIDNEXT", "minus", new String[]{});
        putProd("FACTORIDNEXT", "mult", new String[]{});
        putProd("FACTORIDNEXT", "neq", new String[]{});
        putProd("FACTORIDNEXT", "or", new String[]{});
        putProd("FACTORIDNEXT", "plus", new String[]{});
        putProd("FACTORIDNEXT", "rpar", new String[]{});
        putProd("FACTORIDNEXT", "rsqbr", new String[]{});
        putProd("FACTORIDNEXT", "semi", new String[]{});
        putProd("FACTORIDTAIL", "and", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "comma", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "div", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "dot", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "eq", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "geq", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "gt", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "leq", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "lpar", new String[]{"lpar", "APARAMS", "rpar", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "lsqbr", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "lt", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "minus", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "mult", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "neq", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "or", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "plus", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "rpar", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "rsqbr", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FACTORIDTAIL", "semi", new String[]{"REPTVARIABLE2", "FACTORIDNEXT"});
        putProd("FPARAMS", "float", new String[]{"TYPE", "id", "REPTFPARAMS2", "REPTFPARAMS3"});
        putProd("FPARAMS", "id", new String[]{"TYPE", "id", "REPTFPARAMS2", "REPTFPARAMS3"});
        putProd("FPARAMS", "integer", new String[]{"TYPE", "id", "REPTFPARAMS2", "REPTFPARAMS3"});
        putProd("FPARAMS", "rpar", new String[]{});
        putProd("FPARAMSTAIL", "comma", new String[]{"comma", "TYPE", "id", "REPTFPARAMSTAIL3"});
        putProd("FUNCBODY", "do", new String[]{"OPTFUNCBODY0", "do", "REPTFUNCBODY2", "end"});
        putProd("FUNCBODY", "local", new String[]{"OPTFUNCBODY0", "do", "REPTFUNCBODY2", "end"});
        putProd("FUNCDEF", "id", new String[]{"FUNCHEAD", "FUNCBODY"});
        putProd("FUNCHEAD", "id", new String[]{"id", "FUNCHEAD1", "lpar", "FPARAMS", "rpar", "colon", "FUNCRET"});
        putProd("FUNCHEAD1", "lpar", new String[]{});
        putProd("FUNCHEAD1", "sr", new String[]{"sr", "id"});
        putProd("FUNCRET", "float", new String[]{"TYPE"});
        putProd("FUNCRET", "id", new String[]{"TYPE"});
        putProd("FUNCRET", "integer", new String[]{"TYPE"});
        putProd("FUNCRET", "void", new String[]{"void"});
        putProd("INDICE", "lsqbr", new String[]{"lsqbr", "ARITHEXPR", "rsqbr"});
        putProd("MEMBERDECL", "float", new String[]{"float", "id", "REPTVARDECL2", "semi"});
        putProd("MEMBERDECL", "id", new String[]{"id", "MEMBERDECLID"});
        putProd("MEMBERDECL", "integer", new String[]{"integer", "id", "REPTVARDECL2", "semi"});
        putProd("MEMBERDECLID", "id", new String[]{"id", "REPTVARDECL2", "semi"});
        putProd("MEMBERDECLID", "lpar", new String[]{"lpar", "FPARAMS", "rpar", "colon", "FUNCRET", "semi"});
        putProd("MULTOP", "and", new String[]{"and"});
        putProd("MULTOP", "div", new String[]{"div"});
        putProd("MULTOP", "mult", new String[]{"mult"});
        putProd("OPTCLASSDECL2", "inherits", new String[]{"inherits", "id", "REPTOPTCLASSDECL22"});
        putProd("OPTCLASSDECL2", "lcurbr", new String[]{});
        putProd("OPTFUNCBODY0", "do", new String[]{});
        putProd("OPTFUNCBODY0", "local", new String[]{"local", "REPTOPTFUNCBODY01"});
        putProd("PROG", "class", new String[]{"REPTPROG0", "REPTPROG1", "main", "FUNCBODY"});
        putProd("PROG", "id", new String[]{"REPTPROG0", "REPTPROG1", "main", "FUNCBODY"});
        putProd("PROG", "main", new String[]{"REPTPROG0", "REPTPROG1", "main", "FUNCBODY"});
        putProd("RELEXPR", "floatnum", new String[]{"ARITHEXPR", "RELOP", "ARITHEXPR"});
        putProd("RELEXPR", "id", new String[]{"ARITHEXPR", "RELOP", "ARITHEXPR"});
        putProd("RELEXPR", "intnum", new String[]{"ARITHEXPR", "RELOP", "ARITHEXPR"});
        putProd("RELEXPR", "lpar", new String[]{"ARITHEXPR", "RELOP", "ARITHEXPR"});
        putProd("RELEXPR", "minus", new String[]{"ARITHEXPR", "RELOP", "ARITHEXPR"});
        putProd("RELEXPR", "not", new String[]{"ARITHEXPR", "RELOP", "ARITHEXPR"});
        putProd("RELEXPR", "plus", new String[]{"ARITHEXPR", "RELOP", "ARITHEXPR"});
        putProd("RELOP", "eq", new String[]{"eq"});
        putProd("RELOP", "geq", new String[]{"geq"});
        putProd("RELOP", "gt", new String[]{"gt"});
        putProd("RELOP", "leq", new String[]{"leq"});
        putProd("RELOP", "lt", new String[]{"lt"});
        putProd("RELOP", "neq", new String[]{"neq"});
        putProd("REPTAPARAMS1", "comma", new String[]{"APARAMSTAIL", "REPTAPARAMS1"});
        putProd("REPTAPARAMS1", "rpar", new String[]{});
        putProd("REPTCLASSDECL4", "private", new String[]{"VISIBILITY", "MEMBERDECL", "REPTCLASSDECL4"});
        putProd("REPTCLASSDECL4", "public", new String[]{"VISIBILITY", "MEMBERDECL", "REPTCLASSDECL4"});
        putProd("REPTCLASSDECL4", "rcurbr", new String[]{});
        putProd("REPTFPARAMS2", "comma", new String[]{});
        putProd("REPTFPARAMS2", "lsqbr", new String[]{"ARRAYSIZE", "REPTFPARAMS2"});
        putProd("REPTFPARAMS2", "rpar", new String[]{});
        putProd("REPTFPARAMS3", "comma", new String[]{"FPARAMSTAIL", "REPTFPARAMS3"});
        putProd("REPTFPARAMS3", "rpar", new String[]{});
        putProd("REPTFPARAMSTAIL3", "comma", new String[]{});
        putProd("REPTFPARAMSTAIL3", "lsqbr", new String[]{"ARRAYSIZE", "REPTFPARAMSTAIL3"});
        putProd("REPTFPARAMSTAIL3", "rpar", new String[]{});
        putProd("REPTFUNCBODY2", "end", new String[]{});
        putProd("REPTFUNCBODY2", "id", new String[]{"STATEMENT", "REPTFUNCBODY2"});
        putProd("REPTFUNCBODY2", "if", new String[]{"STATEMENT", "REPTFUNCBODY2"});
        putProd("REPTFUNCBODY2", "read", new String[]{"STATEMENT", "REPTFUNCBODY2"});
        putProd("REPTFUNCBODY2", "return", new String[]{"STATEMENT", "REPTFUNCBODY2"});
        putProd("REPTFUNCBODY2", "while", new String[]{"STATEMENT", "REPTFUNCBODY2"});
        putProd("REPTFUNCBODY2", "write", new String[]{"STATEMENT", "REPTFUNCBODY2"});
        putProd("REPTIDNEST1", "dot", new String[]{});
        putProd("REPTIDNEST1", "equal", new String[]{});
        putProd("REPTIDNEST1", "lsqbr", new String[]{"INDICE", "REPTIDNEST1"});
        putProd("REPTOPTCLASSDECL22", "comma", new String[]{"comma", "id", "REPTOPTCLASSDECL22"});
        putProd("REPTOPTCLASSDECL22", "lcurbr", new String[]{});
        putProd("REPTOPTFUNCBODY01", "do", new String[]{});
        putProd("REPTOPTFUNCBODY01", "float", new String[]{"VARDECL", "REPTOPTFUNCBODY01"});
        putProd("REPTOPTFUNCBODY01", "id", new String[]{"VARDECL", "REPTOPTFUNCBODY01"});
        putProd("REPTOPTFUNCBODY01", "integer", new String[]{"VARDECL", "REPTOPTFUNCBODY01"});
        putProd("REPTPROG0", "class", new String[]{"CLASSDECL", "REPTPROG0"});
        putProd("REPTPROG0", "id", new String[]{});
        putProd("REPTPROG0", "main", new String[]{});
        putProd("REPTPROG1", "id", new String[]{"FUNCDEF", "REPTPROG1"});
        putProd("REPTPROG1", "main", new String[]{});
        putProd("REPTSTATBLOCK1", "end", new String[]{});
        putProd("REPTSTATBLOCK1", "id", new String[]{"STATEMENT", "REPTSTATBLOCK1"});
        putProd("REPTSTATBLOCK1", "if", new String[]{"STATEMENT", "REPTSTATBLOCK1"});
        putProd("REPTSTATBLOCK1", "read", new String[]{"STATEMENT", "REPTSTATBLOCK1"});
        putProd("REPTSTATBLOCK1", "return", new String[]{"STATEMENT", "REPTSTATBLOCK1"});
        putProd("REPTSTATBLOCK1", "while", new String[]{"STATEMENT", "REPTSTATBLOCK1"});
        putProd("REPTSTATBLOCK1", "write", new String[]{"STATEMENT", "REPTSTATBLOCK1"});
        putProd("REPTVARDECL2", "lsqbr", new String[]{"ARRAYSIZE", "REPTVARDECL2"});
        putProd("REPTVARDECL2", "semi", new String[]{});
        putProd("REPTVARIABLE2", "and", new String[]{});
        putProd("REPTVARIABLE2", "comma", new String[]{});
        putProd("REPTVARIABLE2", "div", new String[]{});
        putProd("REPTVARIABLE2", "dot", new String[]{});
        putProd("REPTVARIABLE2", "eq", new String[]{});
        putProd("REPTVARIABLE2", "geq", new String[]{});
        putProd("REPTVARIABLE2", "gt", new String[]{});
        putProd("REPTVARIABLE2", "leq", new String[]{});
        putProd("REPTVARIABLE2", "lsqbr", new String[]{"INDICE", "REPTVARIABLE2"});
        putProd("REPTVARIABLE2", "lt", new String[]{});
        putProd("REPTVARIABLE2", "minus", new String[]{});
        putProd("REPTVARIABLE2", "mult", new String[]{});
        putProd("REPTVARIABLE2", "neq", new String[]{});
        putProd("REPTVARIABLE2", "or", new String[]{});
        putProd("REPTVARIABLE2", "plus", new String[]{});
        putProd("REPTVARIABLE2", "rpar", new String[]{});
        putProd("REPTVARIABLE2", "rsqbr", new String[]{});
        putProd("REPTVARIABLE2", "semi", new String[]{});
        putProd("RIGHTRECARITHEXPR", "comma", new String[]{});
        putProd("RIGHTRECARITHEXPR", "eq", new String[]{});
        putProd("RIGHTRECARITHEXPR", "geq", new String[]{});
        putProd("RIGHTRECARITHEXPR", "gt", new String[]{});
        putProd("RIGHTRECARITHEXPR", "leq", new String[]{});
        putProd("RIGHTRECARITHEXPR", "lt", new String[]{});
        putProd("RIGHTRECARITHEXPR", "minus", new String[]{"ADDOP", "TERM", "RIGHTRECARITHEXPR"});
        putProd("RIGHTRECARITHEXPR", "neq", new String[]{});
        putProd("RIGHTRECARITHEXPR", "or", new String[]{"ADDOP", "TERM", "RIGHTRECARITHEXPR"});
        putProd("RIGHTRECARITHEXPR", "plus", new String[]{"ADDOP", "TERM", "RIGHTRECARITHEXPR"});
        putProd("RIGHTRECARITHEXPR", "rpar", new String[]{});
        putProd("RIGHTRECARITHEXPR", "rsqbr", new String[]{});
        putProd("RIGHTRECARITHEXPR", "semi", new String[]{});
        putProd("RIGHTRECTERM", "and", new String[]{"MULTOP", "FACTOR", "RIGHTRECTERM"});
        putProd("RIGHTRECTERM", "comma", new String[]{});
        putProd("RIGHTRECTERM", "div", new String[]{"MULTOP", "FACTOR", "RIGHTRECTERM"});
        putProd("RIGHTRECTERM", "eq", new String[]{});
        putProd("RIGHTRECTERM", "geq", new String[]{});
        putProd("RIGHTRECTERM", "gt", new String[]{});
        putProd("RIGHTRECTERM", "leq", new String[]{});
        putProd("RIGHTRECTERM", "lt", new String[]{});
        putProd("RIGHTRECTERM", "minus", new String[]{});
        putProd("RIGHTRECTERM", "mult", new String[]{"MULTOP", "FACTOR", "RIGHTRECTERM"});
        putProd("RIGHTRECTERM", "neq", new String[]{});
        putProd("RIGHTRECTERM", "or", new String[]{});
        putProd("RIGHTRECTERM", "plus", new String[]{});
        putProd("RIGHTRECTERM", "rpar", new String[]{});
        putProd("RIGHTRECTERM", "rsqbr", new String[]{});
        putProd("RIGHTRECTERM", "semi", new String[]{});
        putProd("SIGN", "minus", new String[]{"minus"});
        putProd("SIGN", "plus", new String[]{"plus"});
        putProd("START", "class", new String[]{"PROG"});
        putProd("START", "id", new String[]{"PROG"});
        putProd("START", "main", new String[]{"PROG"});
        putProd("STATBLOCK", "do", new String[]{"do", "REPTSTATBLOCK1", "end"});
        putProd("STATBLOCK", "else", new String[]{});
        putProd("STATBLOCK", "id", new String[]{"STATEMENT"});
        putProd("STATBLOCK", "if", new String[]{"STATEMENT"});
        putProd("STATBLOCK", "read", new String[]{"STATEMENT"});
        putProd("STATBLOCK", "return", new String[]{"STATEMENT"});
        putProd("STATBLOCK", "semi", new String[]{});
        putProd("STATBLOCK", "while", new String[]{"STATEMENT"});
        putProd("STATBLOCK", "write", new String[]{"STATEMENT"});
        putProd("STATEMENT", "id", new String[]{"STATEMENTID", "semi"});
        putProd("STATEMENT", "if", new String[]{"if", "lpar", "RELEXPR", "rpar", "then", "STATBLOCK", "else", "STATBLOCK", "semi"});
        putProd("STATEMENT", "read", new String[]{"read", "lpar", "VARIABLE", "rpar", "semi"});
        putProd("STATEMENT", "return", new String[]{"return", "lpar", "EXPR", "rpar", "semi"});
        putProd("STATEMENT", "while", new String[]{"while", "lpar", "RELEXPR", "rpar", "STATBLOCK", "semi"});
        putProd("STATEMENT", "write", new String[]{"write", "lpar", "EXPR", "rpar", "semi"});
        putProd("STATEMENTID", "id", new String[]{"id", "STATEMENTID1"});
        putProd("STATEMENTID1", "dot", new String[]{"REPTIDNEST1", "STATEMENTIDVARTAIL"});
        putProd("STATEMENTID1", "equal", new String[]{"REPTIDNEST1", "STATEMENTIDVARTAIL"});
        putProd("STATEMENTID1", "lpar", new String[]{"lpar", "APARAMS", "rpar", "STATEMENTIDCALLTAIL"});
        putProd("STATEMENTID1", "lsqbr", new String[]{"REPTIDNEST1", "STATEMENTIDVARTAIL"});
        putProd("STATEMENTIDCALLTAIL", "dot", new String[]{"dot", "id", "STATEMENTID1"});
        putProd("STATEMENTIDCALLTAIL", "semi", new String[]{});
        putProd("STATEMENTIDVARTAIL", "dot", new String[]{"dot", "id", "STATEMENTID1"});
        putProd("STATEMENTIDVARTAIL", "equal", new String[]{"ASSIGNOP", "EXPR"});
        putProd("TERM", "floatnum", new String[]{"FACTOR", "RIGHTRECTERM"});
        putProd("TERM", "id", new String[]{"FACTOR", "RIGHTRECTERM"});
        putProd("TERM", "intnum", new String[]{"FACTOR", "RIGHTRECTERM"});
        putProd("TERM", "lpar", new String[]{"FACTOR", "RIGHTRECTERM"});
        putProd("TERM", "minus", new String[]{"FACTOR", "RIGHTRECTERM"});
        putProd("TERM", "not", new String[]{"FACTOR", "RIGHTRECTERM"});
        putProd("TERM", "plus", new String[]{"FACTOR", "RIGHTRECTERM"});
        putProd("TYPE", "float", new String[]{"float"});
        putProd("TYPE", "id", new String[]{"id"});
        putProd("TYPE", "integer", new String[]{"integer"});
        putProd("VARDECL", "float", new String[]{"TYPE", "id", "REPTVARDECL2", "semi"});
        putProd("VARDECL", "id", new String[]{"TYPE", "id", "REPTVARDECL2", "semi"});
        putProd("VARDECL", "integer", new String[]{"TYPE", "id", "REPTVARDECL2", "semi"});
        putProd("VARDOTTAIL", "dot", new String[]{"dot", "id", "VARSEGTAIL"});
        putProd("VARDOTTAIL", "rpar", new String[]{});
        putProd("VARIABLE", "id", new String[]{"id", "VARSEGTAIL"});
        putProd("VARSEGTAIL", "dot", new String[]{"REPTVARIABLE2", "VARDOTTAIL"});
        putProd("VARSEGTAIL", "lpar", new String[]{"lpar", "APARAMS", "rpar", "dot", "id", "VARSEGTAIL"});
        putProd("VARSEGTAIL", "lsqbr", new String[]{"REPTVARIABLE2", "VARDOTTAIL"});
        putProd("VARSEGTAIL", "rpar", new String[]{"REPTVARIABLE2", "VARDOTTAIL"});
        putProd("VISIBILITY", "private", new String[]{"private"});
        putProd("VISIBILITY", "public", new String[]{"public"});
    }

    private static void putProd(String nt, String term, String[] rhs) {
        PARSE_TABLE.put(key(nt, term), rhs);
    }

    public static String[] getProd(String nt, String term) {
        return PARSE_TABLE.get(key(nt, term));
    }

    public static String key(String nt, String term) {
        return nt + "\u0000" + term;
    }

    private static Set<String> setOf(String... items) {
        Set<String> s = new HashSet<>();
        if (items != null) {
            for (String it : items) {
                if (it != null && !it.isEmpty()) s.add(it);
            }
        }
        return s;
    }

    private ParseTableData() {}
}