package br.com.ai316.compiler.rules;

import br.com.ai316.compiler.core.Finding;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import javax.lang.model.type.TypeKind;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import java.util.function.Consumer;

/** Detects a discarded result of a standalone construction of a Throwable. */
public final class DiscardedThrowableRule implements Rule {
    public static final String CODE = "316-JAVA-003";

    @Override
    public void inspect(CompilationUnitTree unit, Trees trees, Types types, Elements elements,
                        Consumer<Finding> report) {
        var throwable = elements.getTypeElement("java.lang.Throwable");
        if (throwable == null) return;
        var throwableType = throwable.asType();

        new TreePathScanner<Void, Void>() {
            @Override
            public Void visitExpressionStatement(ExpressionStatementTree statement, Void unused) {
                // Only a standalone construction; assignment, throw and return are not candidates.
                if (statement.getExpression() instanceof NewClassTree creation) {
                    var path = new TreePath(getCurrentPath(), creation);
                    var createdType = trees.getTypeMirror(path);

                    // Semantic type checking recognizes inherited and anonymous Throwables.
                    if (createdType != null && createdType.getKind() == TypeKind.DECLARED
                            && types.isSubtype(createdType, throwableType)) {
                        long start = trees.getSourcePositions().getStartPosition(unit, creation);
                        if (start >= 0) {
                            report.accept(new Finding(CODE, Finding.Severity.WARNING,
                                    unit.getSourceFile().getName(), unit.getLineMap().getLineNumber(start),
                                    unit.getLineMap().getColumnNumber(start),
                                    "Uma instância de Throwable é criada e seu resultado é descartado.",
                                    "Se a intenção é sinalizar uma falha, considere throw; "
                                            + "se for intencional, revise os efeitos do construtor e documente o uso."));
                        }
                    }
                }
                return super.visitExpressionStatement(statement, unused);
            }
        }.scan(unit, null);
    }
}
