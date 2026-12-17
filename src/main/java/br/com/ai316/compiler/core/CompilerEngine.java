package br.com.ai316.compiler.core;

import br.com.ai316.compiler.rules.*;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.Trees;
import javax.tools.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class CompilerEngine {
    private final List<Rule> rules;

    public CompilerEngine() {
        this(List.of(new StringIdentityRule(), new EmptyCatchRule(), new DiscardedThrowableRule()));
    }

    public CompilerEngine(List<Rule> rules) {
        this.rules = List.copyOf(rules);
    }

    public CompilationResult compile(List<Path> sources, Path output,
                                     String classpath, boolean strict) throws IOException {
        if (sources.isEmpty()) throw new IllegalArgumentException("Nenhum arquivo Java informado.");
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("Instale um JDK 21.");
        Files.createDirectories(output);
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var findings = new ArrayList<Finding>();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            manager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(output));
            var options = new ArrayList<>(List.of("-proc:none", "-Xlint:all"));
            // Some JDK 21 runtime distributions retain javac but omit the release symbol archive.
            if (Runtime.version().feature() == 21
                    && !Files.exists(Path.of(System.getProperty("java.home"), "lib", "ct.sym"))) {
                options.addAll(List.of("-source", "21", "-target", "21"));
            } else {
                options.addAll(List.of("--release", "21"));
            }
            if (classpath != null) options.addAll(List.of("--class-path", classpath));
            var task = (JavacTask) compiler.getTask(null, manager, diagnostics, options,
                    null, manager.getJavaFileObjectsFromPaths(sources));
            var units = new ArrayList<CompilationUnitTree>();
            task.parse().forEach(units::add);
            if (!hasErrors(diagnostics)) task.analyze();
            if (!hasErrors(diagnostics)) {
                var trees = Trees.instance(task);
                for (var unit : units) {
                    for (var rule : rules) {
                        rule.inspect(unit, trees, task.getTypes(), task.getElements(), findings::add);
                    }
                }
            }
            boolean blocked = hasErrors(diagnostics)
                    || findings.stream().anyMatch(f -> f.severity() == Finding.Severity.ERROR)
                    || (strict && (findings.stream().anyMatch(f -> f.severity() == Finding.Severity.WARNING)
                        || diagnostics.getDiagnostics().stream().anyMatch(d ->
                            d.getKind() == Diagnostic.Kind.WARNING || d.getKind() == Diagnostic.Kind.MANDATORY_WARNING)));
            if (!blocked) task.generate();
            diagnostics.getDiagnostics().stream().map(DiagnosticMapper::map).forEach(findings::add);
            findings.sort(Comparator.comparing(Finding::file).thenComparingLong(Finding::line)
                    .thenComparingLong(Finding::column).thenComparing(Finding::code));
            return new CompilationResult(!blocked && !hasErrors(diagnostics), findings);
        }
    }

    private static boolean hasErrors(DiagnosticCollector<JavaFileObject> diagnostics) {
        return diagnostics.getDiagnostics().stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR);
    }
}
