package br.com.ai316.compiler.core;

import java.util.List;

public record CompilationResult(boolean generated, List<Finding> findings) {
    public CompilationResult {
        findings = List.copyOf(findings);
    }

    public boolean hasErrors() {
        return findings.stream().anyMatch(f -> f.severity() == Finding.Severity.ERROR);
    }
}
