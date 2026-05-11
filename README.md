# Compiler Design Project — COMP 442/6421

A complete compiler for a statically-typed, object-oriented language targeting the **Moon RISC assembly machine**. Built in Java as part of Concordia University's Compiler Design course (Winter 2026).

## Compiler Pipeline

The compiler runs in five phases, each building on the previous:

```
Source (.src)
  │
  ├─ 1. Lexical Analysis      → token stream, lexical errors
  ├─ 2. Syntactic Analysis     → parse derivation, syntax errors
  ├─ 3. AST Construction       → abstract syntax tree (text + Graphviz DOT)
  ├─ 4. Semantic Analysis      → symbol tables, semantic errors
  └─ 5. Code Generation        → Moon assembly (.moon)
```

## Source Language Features

The compiled language supports:

- **Primitive types:** `integer`, `float`
- **Classes:** with `public`/`private` members, member functions, and single inheritance (`inherits`)
- **Arrays:** single and multi-dimensional (`integer v[5]`, `integer mat[3][3]`)
- **Functions:** free functions and member functions with parameters and return values
- **Control flow:** `if-then-else`, `while-do-end`
- **Expressions:** arithmetic (`+`, `-`, `*`, `/`), relational (`==`, `<>`, `<`, `>`, `<=`, `>=`), logical (`and`, `or`, `not`)
- **I/O:** `read()`, `write()`
- **Dot operator:** including chained member access (`c.center.x`)

### Example Program

```
class Point {
    public integer x;
    public integer y;
    public sum() : integer;
};

Point::sum() : integer
  do
    return (x + y);
  end

main
  local
    integer v[5];
    integer i;
  do
    i = 0;
    while (i < 5)
      do
        v[i] = i * i;
        write(v[i]);
        i = i + 1;
      end;
  end
```

## Architecture

### Phase 1 — Lexical Analysis
- Hand-coded **DFA-based scanner** with two-character lookahead
- Recognizes 27 token types: keywords, identifiers, integer/float literals, operators, punctuation
- Handles inline (`//`) and block (`/* */`) comments
- Reports errors for invalid tokens with line/column locations

### Phase 2 — Syntactic Analysis
- **LL(1) table-driven predictive parser** with 48 terminals and 65 non-terminals
- **Panic-mode error recovery** using precomputed FIRST and FOLLOW sets
- Outputs full derivation trace

### Phase 3 — AST Construction
- **Syntax-directed translation** via 147 semantic actions embedded in the parse table
- Operator folding converts right-recursive grammar into left-associative binary trees
- Outputs AST in both indented text and Graphviz DOT formats

### Phase 4 — Semantic Analysis
Two-pass traversal using the **Visitor pattern**:

1. **Symbol Table Creation** — builds hierarchical scoped tables (global, class, function) with inheritance linking
2. **Type Checking** — validates types across assignments, expressions, function calls, return statements, and member access

Implements 15 semantic rules including:
- Multiply declared identifiers and shadowed inherited members
- Circular class inheritance detection
- Function overloading/overriding detection
- Array dimensionality and index type validation
- Undeclared variable/function/class detection
- Parameter count and type matching

### Phase 5 — Code Generation
Generates **Moon RISC assembly** with:
- Stack-based activation records (frame pointer at `r14`, return address at `r15`)
- Fixed-point arithmetic (x1000 scaling) for float operations on the integer-only architecture
- Object memory layout with computed member offsets across inheritance chains
- Multi-dimensional array addressing with stride calculations
- Static return buffers for class-typed function returns
- Branching for `if-then-else` and `while` loops

## Project Structure

```
├── CompilerDriver.java           # Main driver — orchestrates all phases
├── Lexer.java                    # DFA-based lexical analyzer
├── Token.java / TokenType.java   # Token representation and types
├── LL1Parser.java                # LL(1) table-driven parser
├── ParseTableData.java           # Parse table (FIRST/FOLLOW sets)
├── ActionizedGrammarData.java    # Grammar with embedded semantic actions
├── SemanticActions.java          # 147 AST-building semantic actions
├── ASTNode.java                  # AST node structure
├── ASTOutput.java                # AST text and DOT output
├── ASTTransforms.java            # AST normalization (operator folding, etc.)
├── Visitor.java                  # Visitor pattern base class
├── SymTab.java                   # Symbol table (scoped, with inheritance)
├── SymTabEntry.java              # Symbol table entry
├── SymTabCreationVisitor.java    # Pass 1: symbol table construction
├── SymTabPrinter.java            # Symbol table formatted output
├── TypeCheckingVisitor.java      # Pass 2: type checking
├── SemanticIssue.java            # Semantic error/warning representation
├── SemanticIssueReporter.java    # Error normalization and reporting
├── CodeGenerationVisitor.java    # Pass 3: Moon assembly generation
├── TerminalMapper.java           # Token-to-terminal mapping
├── SemTabEntryKind.java          # Symbol table entry kind enum
└── t*.src                        # Test programs covering all compiler phases
```

## Test Suite

18 test programs covering all compiler phases:

| Test | Phase | Description |
|------|-------|-------------|
| `t01`–`t02` | Lexical | Valid tokens, lexical errors |
| `t03`–`t04` | Syntax | All language constructs, syntax error recovery |
| `t05` | Symbol Table | Full symbol table with classes and inheritance |
| `t06`–`t13` | Semantic | Declarations, shadowing, overloading, type errors, undeclared identifiers, arrays, circular inheritance, dot operator |
| `t14`–`t18` | Code Gen | Memory/expressions, objects, functions, member functions, control flow |

## Usage

```bash
# Compile all source files
javac *.java

# Run compiler on all .src files in the current directory
java CompilerDriver

# Or run on a specific file by placing only that .src in the working directory
```

### Output Files

For each input `example.src`, the compiler produces:

| File | Contents |
|------|----------|
| `.outlextokens` | Token stream |
| `.outlexerrors` | Lexical errors |
| `.outderivation` | Parse derivation steps |
| `.outsyntaxerrors` | Syntax errors |
| `.ast.outast` | AST (indented text) |
| `.dot.outast` | AST (Graphviz DOT) |
| `.outsymboltables` | Symbol table hierarchy |
| `.outsemanticerrors` | Semantic errors/warnings |
| `.moon` | Generated Moon assembly |

## Target: Moon Machine

The Moon machine is a simple RISC architecture used for teaching. Key registers:
- `r14` — stack/frame pointer
- `r15` — link register (return address)
- `r13` — return value register
- `r1`–`r3` — expression evaluation

Generated code uses runtime library functions (`putint`, `getint`, `putfloat`, `getfloat`) for I/O.

## Built With

- **Java** — compiler implementation
- **Moon Assembly** — target language
- **Graphviz** — AST visualization (optional)
