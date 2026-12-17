package br.com.ai316.compiler;

import br.com.ai316.compiler.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class CompilerTest {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("316-test-");
        try {
            var engine = new CompilerEngine();
            Path valid = source(root, "Valid", "class Valid { int n = 1; }");
            var ok = engine.compile(List.of(valid), root.resolve("ok"), null, false);
            check(ok.generated() && Files.exists(root.resolve("ok/Valid.class")) && ok.findings().isEmpty(),
                    "Compilação válida e bytecode");

            Path invalid = source(root, "Invalid", "class Invalid { int n = \"text\"; }");
            var bad = engine.compile(List.of(invalid), root.resolve("bad"), null, false);
            check(!bad.generated() && bad.hasErrors() && !Files.exists(root.resolve("bad/Invalid.class")),
                    "Erro de tipo bloqueia bytecode");

            Path compare = source(root, "Compare", "class Compare { boolean f(String a, String b) { return a == b; } }");
            var warning = engine.compile(List.of(compare), root.resolve("warn"), null, false);
            check(warning.generated() && has(warning, "316-JAVA-001") && warning.findings().getFirst().line() == 1,
                    "Regra de identidade String com posição");

            Path negative = source(root, "Negative", "class Negative { boolean f(String a, String b) { return a != b; } }");
            check(has(engine.compile(List.of(negative), root.resolve("negative"), null, false), "316-JAVA-001"),
                    "Regra também identifica !=");

            var strict = engine.compile(List.of(compare), root.resolve("strict"), null, true);
            check(!strict.generated() && !strict.hasErrors() && !Files.exists(root.resolve("strict/Compare.class")),
                    "Modo estrito impede geração antes de gravar classes");

            Path clean = source(root, "Clean", "class Clean { boolean f(String a, String b) { return java.util.Objects.equals(a,b) && a != null; } boolean g(int x,int y) { return x == y; } }");
            check(engine.compile(List.of(clean), root.resolve("clean"), null, false).findings().isEmpty(),
                    "Sem alertas de identidade para equals, null ou primitivos");

            Path ignored = source(root, "Ignored", "class Ignored { void f() { try { Integer.parseInt(\"a\"); } catch (RuntimeException e) {} } }");
            check(has(engine.compile(List.of(ignored), root.resolve("ignored"), null, false), "316-JAVA-002"),
                    "Catch vazio identificado");

            Path handled = source(root, "Handled", "class Handled { void f() { try { Integer.parseInt(\"a\"); } catch (RuntimeException e) { throw e; } } }");
            check(!has(engine.compile(List.of(handled), root.resolve("handled"), null, false), "316-JAVA-002"),
                    "Catch com tratamento não dispara regra");

            Path broken = source(root, "Broken", "class Broken { int x = ; }");
            check(engine.compile(List.of(broken), root.resolve("broken"), null, false).hasErrors(),
                    "Erro sintático reportado");

            var buffer = new ByteArrayOutputStream();
            try (var output = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
                check(Main.run(new String[]{"--strict", "--out", root.resolve("cli").toString(),
                        compare.toString()}, output, output) == 1
                        && buffer.toString(StandardCharsets.UTF_8).contains("316-JAVA-001"), "CLI exit code e diagnóstico");
                check(Main.run(new String[]{"--out"}, output, output) == 2, "CLI trata opção sem valor");
            }
            System.out.println("OK: " + passed + " testes passaram.");
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
    }

    private static Path source(Path root, String name, String content) throws IOException {
        return Files.writeString(root.resolve(name + ".java"), content);
    }

    private static boolean has(CompilationResult result, String code) {
        return result.findings().stream().anyMatch(f -> f.code().equals(code));
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        System.out.println("PASS: " + name);
        passed++;
    }
}
