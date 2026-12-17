package br.com.ai316.compiler.ai;

import br.com.ai316.compiler.core.Finding;
import java.util.ArrayList;

public final class AiPromptTest {
    public static void main(String[] args) {
        var findings = new ArrayList<Finding>();
        for (int i = 0; i < 10; i++) {
            var message = "diagnostic-" + i + "-" + "x".repeat(900);
            findings.add(new Finding("R-" + i, Finding.Severity.WARNING, "/private/source.java",
                    1, 1, message, "private-advice"));
            findings.add(new Finding("R-" + i, Finding.Severity.WARNING, "/private/other.java",
                    2, 1, message, "private-advice"));
        }
        var prompt = OllamaAdvisor.buildPrompt(findings);
        if (prompt.contains("/private/") || prompt.contains("private-advice")
                || prompt.contains("R-8:") || !prompt.contains("R-7:")
                || prompt.indexOf("R-0:") != prompt.lastIndexOf("R-0:") || prompt.length() > 4000) {
            throw new AssertionError("O prompt precisa ser limitado, deduplicado e sem caminhos explícitos.");
        }
        try {
            new OllamaAdvisor("--invalid");
            throw new AssertionError("Modelo que se parece com flag deve ser rejeitado.");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
        System.out.println("PASS: limite de diagnósticos, deduplicação, omissão de caminhos e validação de modelo");
    }
}
