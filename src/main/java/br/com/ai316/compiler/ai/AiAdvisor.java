package br.com.ai316.compiler.ai;

import br.com.ai316.compiler.core.Finding;
import java.io.IOException;
import java.util.List;

@FunctionalInterface
public interface AiAdvisor {
    String suggest(List<Finding> findings) throws IOException, InterruptedException;
}
