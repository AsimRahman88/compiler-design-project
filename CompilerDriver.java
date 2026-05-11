import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

public class CompilerDriver {
    public static void main(String[] args) {
        Path target = Paths.get(args.length > 0 ? args[0] : ".");

        List<Path> srcFiles;
        if (Files.isRegularFile(target)) {
            if (!target.getFileName().toString().endsWith(".src")) {
                System.err.println("Not a .src file: " + target.toAbsolutePath());
                System.exit(2);
            }
            srcFiles = Collections.singletonList(target);
        } else if (Files.isDirectory(target)) {
            try {
                srcFiles = Files.list(target)
                        .filter(p -> p.getFileName().toString().endsWith(".src"))
                        .sorted()
                        .collect(Collectors.toList());
            } catch (IOException e) {
                System.err.println("Cannot list directory: " + e.getMessage());
                return;
            }
        } else {
            System.err.println("Not a file or directory: " + target.toAbsolutePath());
            System.exit(2);
            return; 
        }

        for (Path src : srcFiles) {
            try {
                analyze(src);
                System.out.println("[OK] " + src.getFileName() + " -> all phases complete");
            } catch (Exception e) {
                System.err.println("Failed on " + src.getFileName() + ": " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    private static void analyze(Path src) throws Exception {
        String baseName = src.toString().substring(0, src.toString().length() - 4);

        Path lexTokens = Paths.get(baseName + ".outlextokens");
        Path lexErrors = Paths.get(baseName + ".outlexerrors");
        Path lexFlaci = Paths.get(baseName + ".outlextokensflaci");
        Path deriv = Paths.get(baseName + ".outderivation");
        Path syntaxErrors = Paths.get(baseName + ".outsyntaxerrors");
        Path astTxt = Paths.get(baseName + ".ast.outast");
        Path astDot = Paths.get(baseName + ".dot.outast");

        Path outSymTables = Paths.get(baseName + ".outsymboltables");
        Path outSemantic = Paths.get(baseName + ".outsemanticerrors");

        List<String> sourceLines = Files.readAllLines(src);
        SymTabCreationVisitor.setCurrentSourceLines(sourceLines);

        runLexicalAnalysis(src, lexTokens, lexErrors, lexFlaci);

        ASTNode root;
        try (
                Reader reader = Files.newBufferedReader(src);
                Writer derivOut = Files.newBufferedWriter(deriv);
                Writer errOut = Files.newBufferedWriter(syntaxErrors)
        ) {
            LL1Parser parser = new LL1Parser(reader, derivOut, errOut);
            parser.parse();
            root = parser.getAstRoot();
        }

        try (
                Writer astOut = Files.newBufferedWriter(astTxt);
                Writer dotOut = Files.newBufferedWriter(astDot)
        ) {
            ASTOutput.writeText(root, astOut);
            ASTOutput.writeDot(root, dotOut);
        }

        SymTabCreationVisitor symVisitor = new SymTabCreationVisitor();
        if (root != null) {
            root.accept(symVisitor);
        }

        TypeCheckingVisitor typeVisitor =
                new TypeCheckingVisitor(symVisitor.getGlobalTable(), symVisitor.getIssues());
        if (root != null) {
            root.accept(typeVisitor);
        }

        try (Writer semanticOut = Files.newBufferedWriter(outSemantic)) {
            SemanticIssueReporter.write(typeVisitor.getIssues(), semanticOut);
        }

        if (root != null) {
            CodeGenerationVisitor codeGen =
                    new CodeGenerationVisitor(symVisitor.getGlobalTable());
            root.accept(codeGen);
            Path moonFile = Paths.get(baseName + ".moon");
            Files.writeString(moonFile, codeGen.getMoonCode());
        }

        try (Writer out = Files.newBufferedWriter(outSymTables)) {
            SymTabPrinter.write(symVisitor.getGlobalTable(), out);
        }
    }

    private static void runLexicalAnalysis(Path src, Path tokensFile, Path errorsFile, Path flaciFile)
            throws IOException {
        try (
                BufferedReader reader = Files.newBufferedReader(src);
                BufferedWriter tokenWriter = Files.newBufferedWriter(tokensFile);
                BufferedWriter errorWriter = Files.newBufferedWriter(errorsFile);
                BufferedWriter flaciWriter = Files.newBufferedWriter(flaciFile)
        ) {
            Lexer lexer = new Lexer(reader);

            Token token;
            int currentLine = -1;
            boolean firstOnLine = true;

            while ((token = lexer.nextToken()) != null) {
                if (token.isError()) {
                    errorWriter.write(token.toErrorString());
                    errorWriter.newLine();
                }

                int tokLine = token.getLine();

                if (tokLine != currentLine) {
                    if (currentLine != -1) {
                        tokenWriter.newLine();
                    }
                    currentLine = tokLine;
                    firstOnLine = true;
                }

                if (!token.isError() && !token.isComment()) {
                    flaciWriter.write(token.toFlaciString());
                    flaciWriter.write(" ");
                }

                if (!firstOnLine) {
                    tokenWriter.write(" ");
                }
                tokenWriter.write(token.toTokensFileString());
                firstOnLine = false;
            }

            flaciWriter.newLine();

            if (currentLine != -1) {
                tokenWriter.newLine();
            }
        }
    }
}