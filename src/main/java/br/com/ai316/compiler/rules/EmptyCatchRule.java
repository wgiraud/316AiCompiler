package br.com.ai316.compiler.rules;

import br.com.ai316.compiler.core.Finding;
import com.sun.source.tree.*;
import com.sun.source.util.*;
import javax.lang.model.util.*;
import java.util.function.Consumer;

public final class EmptyCatchRule implements Rule {
    @Override
    public void inspect(CompilationUnitTree unit, Trees trees, Types types, Elements elements,
                        Consumer<Finding> report) {
        new TreePathScanner<Void, Void>() {
            @Override
            public Void visitCatch(CatchTree node, Void unused) {
                if (node.getBlock().getStatements().isEmpty()) {
                    long start = trees.getSourcePositions().getStartPosition(unit, node);
                    if (start >= 0) {
                        report.accept(new Finding("316-JAVA-002", Finding.Severity.WARNING,
                                unit.getSourceFile().getName(), unit.getLineMap().getLineNumber(start),
                                unit.getLineMap().getColumnNumber(start),
                                "Bloco catch vazio pode ocultar falhas.",
                                "Trate, propague ou registre a exceção de forma apropriada; confirme se ignorá-la é intencional."));
                    }
                }
                return super.visitCatch(node, unused);
            }
        }.scan(unit, null);
    }
}
