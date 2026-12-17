# Guia prático: como o 316AiCompiler funciona

O objetivo deste guia é aprender compiladores a partir do nosso código real. O MVP utiliza o frontend e o backend do javac (JDK 21), acrescenta regras semânticas próprias e oferece uma camada de IA opcional. Ainda não implementamos um lexer, parser ou backend Java independentes.

## 1. As fases da compilação

Imagine o arquivo:

```java
class Exemplo {
    void validar() {
        new IllegalStateException("falha");
    }
}
```

### 1.1 Análise léxica (lexer)

O código é uma sequência de caracteres. O lexer reconhece tokens como `class`, identificador `Exemplo`, `{`, `void`, `new`, identificador de tipo, literal String e `;`. Espaços e comentários ajudam a separar elementos, mas não são todos nós da AST.

Nós não fazemos essa tokenização: o javac já conhece as regras léxicas do Java.

### 1.2 Análise sintática (parser)

O parser interpreta os tokens segundo a gramática Java. Ele constrói uma **AST** (Abstract Syntax Tree), uma árvore hierárquica da estrutura do programa. Representação simplificada para o exemplo:

```text
COMPILATION_UNIT
  CLASS Exemplo
    METHOD validar
      BLOCK
        EXPRESSION_STATEMENT
          NEW_CLASS IllegalStateException
            STRING_LITERAL "falha"
```

A AST não é bytecode e não é uma cópia de todos os caracteres. Tipos de nós representam o significado sintático de cada construção. A posição no código-fonte permanece acessível por APIs do compilador.

Um erro como `int n = ;` viola a gramática. Não precisamos pedir ajuda à IA para identificá-lo.

### 1.3 Análise semântica (attribution e outros checks)

Depois da sintaxe, o compilador resolve nomes, escopos, símbolos, tipos, métodos e regras da linguagem. Exemplo: `int n = "texto";` tem sintaxe válida, mas tipos incompatíveis.

Aqui obtemos o tipo real de `new IllegalStateException(...)`: uma classe que herda de RuntimeException, Exception e Throwable. Uma classe qualquer chamada `Exception` não é necessariamente um Throwable.

O compilador também realiza verificações de fluxo exigidas pela linguagem, como inicialização definida de variáveis. Isso não equivale a provar toda a lógica de negócio.

O 316 insere suas regras **depois de analisar os tipos e antes da geração de bytecode**. Na implementação atual, se o javac já tiver erros de sintaxe ou semântica, as regras adicionais não são executadas naquele lote.

### 1.4 Bytecode

Se a política de compilação aprovar, o javac gera arquivos `.class` com instruções para a JVM. A JVM interpreta e/ou compila trechos para código de máquina em tempo de execução, por exemplo por meio do JIT. Isso é diferente da etapa de geração do arquivo `.class`.

```mermaid
flowchart TD
    A[Texto Java] --> B[Lexer e parser do javac]
    B --> C[AST]
    C --> D[Resolução de símbolos e tipos: javac]
    D --> E[Regras semânticas 316]
    E --> F{Política de compilação}
    F -->|Aprova| G[javac gera bytecode]
    F -->|Bloqueia| H[Diagnósticos]
    G --> H
    H -. --ai opcional .-> I[Ollama: explicação]
```

## 2. Conhecendo as classes reais

| Arquivo | Papel |
|---|---|
| `Main.java` | CLI: recebe argumentos, paths, --strict, --out, --classpath, --ai e imprime resultados. |
| `core/CompilerEngine.java` | Orquestra a API do javac, as regras e a política de geração. |
| `core/Finding.java` | Representa um diagnóstico: código estável, severidade, arquivo, linha, coluna, mensagem e recomendação. |
| `core/CompilationResult.java` | Resultado do build: indicação de geração e lista imutável de achados. |
| `core/DiagnosticMapper.java` | Converte diagnósticos originais do javac no formato Finding e adiciona recomendações determinísticas. |
| `rules/Rule.java` | Contrato de uma regra: unidade AST, Trees, Types, Elements e consumidor de Finding. |
| `rules/StringIdentityRule.java` | 316-JAVA-001; igualdade de referências entre dois operandos String. |
| `rules/EmptyCatchRule.java` | 316-JAVA-002; catch sem instruções. |
| `rules/DiscardedThrowableRule.java` | 316-JAVA-003; instância avulsa de Throwable cujo resultado é descartado. |
| `ai/AiAdvisor.java` | Contrato para provedores de IA. |
| `ai/OllamaAdvisor.java` | Adaptador opcional para o servidor local Ollama. |
| `CompilerTest.java` | Verifica semântica, falsos positivos conhecidos, modo estrito e CLI. |
| `scripts/compare_compilers.py` | Executa corpus idêntico e registra resultados das ferramentas. |

## 3. A orquestração do CompilerEngine

O núcleo obtém um compilador via `ToolProvider.getSystemJavaCompiler()`. Se não estiver disponível, precisamos de um JDK e não somente de um runtime sem as classes do compilador.

- `StandardJavaFileManager`: controla leitura dos fontes, classpath e destino das classes.
- `DiagnosticCollector`: recebe erros/avisos e suas posições.
- `JavacTask`: oferece etapas separadas ao invés de uma compilação opaca.

Trecho reduzido do fluxo real (omissões para destacar a arquitetura):

```java
var task = (JavacTask) compiler.getTask(
    null, manager, diagnostics, options, null,
    manager.getJavaFileObjectsFromPaths(sources)
);

var units = new ArrayList<CompilationUnitTree>();
task.parse().forEach(units::add);
if (!hasErrors(diagnostics)) task.analyze();

if (!hasErrors(diagnostics)) {
    var trees = Trees.instance(task);
    for (var unit : units) {
        for (var rule : rules) {
            rule.inspect(unit, trees, task.getTypes(),
                         task.getElements(), findings::add);
        }
    }
}
```

`parse()` retorna as unidades de compilação com ASTs. `analyze()` disponibiliza a informação de tipos. `Trees.instance(task)` liga ASTs, resolução semântica e posições de origem. `findings::add` é uma referência a método: cada regra envia achados sem gerenciar a lista nem decidir se a compilação será bloqueada.

O motor reúne os diagnósticos do javac e os nossos. Se não estiver bloqueado, chama `task.generate()`. No modo normal um WARNING é emitido sem impedir a geração; em `--strict` os avisos também bloqueiam. A lista final é ordenada por arquivo/linha/coluna/código.

As opções atuais são Java 21, `-Xlint:all`, encoding UTF-8 e `-proc:none` (não executar annotation processors). Por isso o MVP ainda não pode simplesmente substituir o build de um projeto com Lombok ou MapStruct.

## 4. Implementando a regra 316-JAVA-003

### O problema

```java
new IllegalStateException("falha");
```

Isto é sintática e semanticamente Java válido: cria uma instância e descarta a referência. A intenção provável pode ser lançar uma exceção, mas não podemos saber isso com certeza. Construtores personalizados também podem ter efeitos colaterais.

### O contraste

```java
throw new IllegalStateException("falha");
```

Na segunda versão o método lança a exceção. A AST tem um nó THROW em vez de uma EXPRESSION_STATEMENT na posição da instrução. Em um retorno ou atribuição, o resultado da construção também é utilizado.

### Como detectar sem regex

Trecho essencial de `DiscardedThrowableRule`:

```java
if (statement.getExpression() instanceof NewClassTree creation) {
    var path = new TreePath(getCurrentPath(), creation);
    var createdType = trees.getTypeMirror(path);

    if (createdType != null
            && createdType.getKind() == TypeKind.DECLARED
            && types.isSubtype(createdType, throwableType)) {
        // Emite um Finding com código estável 316-JAVA-003.
    }
}
```

1. **ExpressionStatementTree**: a construção deve estar como expressão avulsa em uma instrução. Não procuramos todo `new` indiscriminadamente.
2. **NewClassTree**: o operador `new` está realmente instanciando uma classe.
3. **TreePath**: descreve a rota até o nó — importante para recuperar símbolos e tipos resolvidos.
4. **TypeMirror**: representa o tipo Java identificado pela análise, não uma String com o nome da classe.
5. **Types.isSubtype**: consulta a relação de subtipos; assim reconhecemos RuntimeException, Exception, Error e classes personalizadas que herdam de Throwable.
6. **SourcePositions + LineMap**: convertem offset do nó em linha/coluna, apontando para o `new`.
7. **Finding**: comunica a evidência por um código estável, warning e recomendação.
8. **super.visitExpressionStatement**: continua a visita a nós descendentes, inclusive possíveis construções dentro de blocos de classes anônimas.

A regra usa `TreePathScanner<Void, Void>`: um Visitor para navegar pela árvore com contexto de caminho. Os dois tipos genéricos são Void porque não precisamos de um valor de retorno nem de parâmetro adicional.

A diferença em relação a buscar a palavra "Exception" é que `new Failure()` será denunciado se Failure estender Throwable. Uma classe não relacionada que se chame Exception não será.

### Limites conhecidos

O alerta identifica o descarte sintático do resultado. Não procura efeitos colaterais de construtores, instâncias salvas e nunca utilizadas, métodos de fábrica que retornam Throwable nem lambdas de corpo expressão com resultado descartado. Também não é um detector de intenção. Não aplicamos `throw` automaticamente.

## 5. Verificando pelo bytecode na prática

Compile o exemplo incorreto com emissão de warning no modo normal:

```bash
bash scripts/build.sh
java -jar build/316aicompiler.jar --out build/throwable-demo examples/DiscardedThrowable.java
javap -c -classpath build/throwable-demo DiscardedThrowable
```

O método `demonstrate` contém:

```text
0: new           // aloca a instância
3: dup           // duplica a referência na pilha
4: ldc           // carrega a mensagem
6: invokespecial // chama o construtor
9: pop           // descarta a referência
10: return       // retorna normalmente
```

Altere uma **cópia** do exemplo para usar `throw new IllegalStateException(...)` e compile novamente. A instrução `pop` é substituída por `athrow`, que lança a exceção. Assim conseguimos relacionar a AST ao comportamento expresso no bytecode. Não precisamos executar o aplicativo para identificar essa diferença.

O modo estrito do exemplo original deve retornar código de saída 1:

```bash
java -jar build/316aicompiler.jar --strict --out build/strict-demo examples/DiscardedThrowable.java
echo $?
```

A geração é bloqueada antes de gravar o bytecode naquele build. Use pasta de saída nova para não confundir classes de builds anteriores.

## 6. Nossa arquitetura de IA

`AiAdvisor` é uma interface que permite trocar de provedor. `OllamaAdvisor` implementa o contrato usando `ProcessBuilder` para executar `ollama run` com o modelo escolhido. O adaptador:

- Só roda quando o usuário passa `--ai` e existem avisos/erros.
- Deduplica diagnósticos, limita a oito mensagens e a 400 caracteres por mensagem.
- Aponta o servidor para loopback, aplica timeout e limita a leitura da resposta.
- Nunca modifica fontes nem muda o resultado de aprovação da compilação.

Os diagnósticos podem conter símbolos e fragmentos: confirme que o modelo está realmente local e não use dados confidenciais. A resposta não é uma prova de correção. O Ollama real ainda precisa ser validado na VM.

A próxima evolução será a IA propor um patch estruturado, validar seu alcance em uma cópia descartável e executá-lo somente após aprovação, recompilação e testes isolados. Não confundir geração textual com otimização ou correção verificada.

## 7. Usando Compiler Comparison para aprender

```bash
bash scripts/test.sh
python3 scripts/compare_compilers.py --output build/comparison/baseline
```

O corpus tem casos válidos, inválidos, riscos e alertas intencionais. Com a regra 003, dead-exception passa a ser sinalizado também pelo 316. CustomThrowable verifica resolução de herança. UsedThrowable e OrdinaryConstruction verificam que não devemos denunciar o uso real do objeto ou classes comuns.

O job de referência usa Error Prone, com erros do plugin rebaixados a warnings, para comparar os achados. Não estamos substituindo nem derrotando o Error Prone: o corpus inicial é pequeno e direcionado. Os tempos são medições únicas de processos, não benchmarks.

## 8. Exercícios para dominar o compilador

1. Rode o exemplo de Throwable descartado e compare o bytecode antes/depois de adicionar throw.
2. Declare uma classe Failure que herde de RuntimeException. Crie a instância sem usar o resultado. Por que a regra a detecta, mesmo sem "Exception" no nome?
3. Declare uma classe comum que se chame Exception. Explique por que não ocorre 316-JAVA-003.
4. Escreva um método que retorna uma nova Exception. Identifique a diferença na AST (RETURN).
5. Leia `CompilerEngine` e tente registrar uma regra de sua autoria, com testes positivos e negativos. Sugestão: avaliar o resultado de uma chamada específica descartado, começando por uma API conhecida. Não atribua automaticamente um problema a todas as chamadas que retornam valor.

## Referências oficiais

- [JavacTask, JDK 21](https://docs.oracle.com/en/java/javase/21/docs/api/jdk.compiler/com/sun/source/util/JavacTask.html)
- [TreePathScanner](https://docs.oracle.com/en/java/javase/21/docs/api/jdk.compiler/com/sun/source/util/TreePathScanner.html)
- [Trees](https://docs.oracle.com/en/java/javase/21/docs/api/jdk.compiler/com/sun/source/util/Trees.html)
- [Types](https://docs.oracle.com/en/java/javase/21/docs/api/java.compiler/javax/lang/model/util/Types.html)
- [Java Language Specification: Expressions](https://docs.oracle.com/javase/specs/jls/se21/html/jls-15.html)
