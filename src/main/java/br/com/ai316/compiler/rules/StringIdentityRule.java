package br.com.ai316.compiler.rules;

import br.com.ai316.compiler.core.Finding;
import com.sun.source.tree.*;
import com.sun.source.util.*;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.*;
import java.util.function.Consumer;

public final class StringIdentityRule implements Rule {
    @Override
    public void inspect(CompilationUnitTree unit, Trees trees, Types types, Elements elements,
                        Consumer<Finding> report) {
        var stringType = elements.getTypeElement("java.lang.String").asType();
        new TreePathScanner<Void, Void>() {
            @Override
            public Void visitBinary(BinaryTree node, Void unused) {
                if (node.getKind() == Tree.Kind.EQUAL_TO || node.getKind() == Tree.Kind.NOT_EQUAL_TO) {
                    TypeMirror left = trees.getTypeMirror(new TreePath(getCurrentPath(), node.getLeftOperand()));
                    TypeMirror right = trees.getTypeMirror(new TreePath(getCurrentPath(), node.getRightOperand()));
                    if (left != null && right != null && types.isSameType(left, stringType)
                            && types.isSameType(right, stringType)) {
                        long start = trees.getSourcePositions().getStartPosition(unit, node);
                        if (start >= 0) {
                            report.accept(new Finding("316-JAVA-001", Finding.Severity.WARNING,
                                    unit.getSourceFile().getName(), unit.getLineMap().getLineNumber(start),
                                    unit.getLineMap().getColumnNumber(start),
                                    "Comparação de Strings por identidade, não pelo conteúdo.",
                                    "Se a intenção é comparar conteúdo, use Objects.equals(a, b); negue o resultado para !=."));
                        }
                    }
                }
                return super.visitBinary(node, unused);
            }
        }.scan(unit, null);
    }
}
