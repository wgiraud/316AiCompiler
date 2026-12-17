package br.com.ai316.compiler.core;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import java.util.Locale;

final class DiagnosticMapper {
    private DiagnosticMapper() {}

    static Finding map(Diagnostic<? extends JavaFileObject> d) {
        var severity = switch (d.getKind()) {
            case ERROR -> Finding.Severity.ERROR;
            case WARNING, MANDATORY_WARNING -> Finding.Severity.WARNING;
            default -> Finding.Severity.INFO;
        };
        String code = d.getCode();
        String advice;
        if (code.startsWith("compiler.err.cant.resolve")) {
            advice = "Verifique declaração, nome, importação, escopo e classpath do símbolo.";
        } else if (code.equals("compiler.err.prob.found.req")) {
            advice = "Compare o tipo recebido com o exigido; não use conversões sem verificar o comportamento.";
        } else if (code.equals("compiler.err.expected")) {
            advice = "Confira o token esperado e a linha anterior; a posição pode ser consequência de um erro anterior.";
        } else {
            advice = "Revise a mensagem e a posição fornecidas pelo compilador.";
        }
        return new Finding(code, severity, d.getSource() == null ? "-" : d.getSource().getName(),
                d.getLineNumber(), d.getColumnNumber(), d.getMessage(Locale.ROOT), advice);
    }
}
