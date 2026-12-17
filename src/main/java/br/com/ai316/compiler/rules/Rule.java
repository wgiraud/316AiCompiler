package br.com.ai316.compiler.rules;

import br.com.ai316.compiler.core.Finding;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.Trees;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import java.util.function.Consumer;

public interface Rule {
    void inspect(CompilationUnitTree unit, Trees trees, Types types, Elements elements,
                 Consumer<Finding> report);
}
