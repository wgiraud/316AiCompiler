package br.com.ai316.compiler;

import br.com.ai316.compiler.ai.OllamaAdvisor;
import br.com.ai316.compiler.core.CompilerEngine;
import br.com.ai316.compiler.core.Finding;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.*;
import java.util.*;

public final class Main {
    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0 || Arrays.asList(args).contains("--help")) {
            out.println("316AiCompiler | Java 21\n"
                    + "Uso: java -jar build/316aicompiler.jar [--out dir] [--classpath cp] "
                    + "[--strict] [--ai modelo] <arquivo.java|diretorio> ...");
            return args.length == 0 ? 2 : 0;
        }
        try {
            Path output = Path.of("build", "compiled");
            String classpath = null, model = null;
            boolean strict = false;
            var sources = new TreeSet<Path>();
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--out" -> output = Path.of(value(args, ++i, "--out"));
                    case "--classpath" -> classpath = value(args, ++i, "--classpath");
                    case "--ai" -> model = value(args, ++i, "--ai");
                    case "--strict" -> strict = true;
                    default -> {
                        if (args[i].startsWith("-")) throw new IllegalArgumentException("Opção inválida: " + args[i]);
                        var path = Path.of(args[i]).toAbsolutePath().normalize();
                        if (Files.isDirectory(path)) {
                            try (var files = Files.walk(path)) {
                                files.filter(Files::isRegularFile).filter(Main::isJava).forEach(sources::add);
                            }
                        } else if (Files.isRegularFile(path) && isJava(path)) {
                            sources.add(path);
                        } else throw new IllegalArgumentException("Arquivo Java inválido: " + path);
                    }
                }
            }
            var advisor = model == null ? null : new OllamaAdvisor(model);
            var result = new CompilerEngine().compile(List.copyOf(sources), output, classpath, strict);
            for (Finding f : result.findings()) {
                out.printf("[%s] %s %s:%d:%d%n  %s%n  Sugestão: %s%n",
                        f.severity(), f.code(), f.file(), f.line(), f.column(), f.message(), f.recommendation());
            }
            if (advisor != null && result.findings().stream().anyMatch(f -> f.severity() != Finding.Severity.INFO)) {
                try {
                    out.println("\nIA experimental (não verificada):\n" + advisor.suggest(result.findings()));
                } catch (IOException e) {
                    err.println("IA indisponível; diagnóstico original preservado: " + e.getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    err.println("IA interrompida; diagnóstico original preservado.");
                }
            }
            out.println(result.generated() ? "Compilação concluída: " + output : "Compilação bloqueada ou com falha.");
            return result.generated() ? 0 : 1;
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            err.println("316AiCompiler: " + e.getMessage());
            return 2;
        }
    }

    private static String value(String[] args, int i, String option) {
        if (i >= args.length || args[i].startsWith("--")) throw new IllegalArgumentException("Valor ausente: " + option);
        return args[i];
    }

    private static boolean isJava(Path path) {
        return path.getFileName().toString().endsWith(".java");
    }
}
