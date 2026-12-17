# Estratégia do 316AiCompiler

## O cenário atual

| Ferramenta | Especialidade | Nossa posição |
|---|---|---|
| javac | Sintaxe, tipos, bytecode, lint e outros checks da linguagem | Reutilizar o backend; não reinventar a especificação Java |
| Error Prone | Regras semânticas no compilador, inclusive sugestões e patches | Referência técnica e baseline de comparação, não uma novidade nossa |
| SonarQube | Qualidade, dívida técnica e segurança; AI CodeFix em edições elegíveis | Não duplicar centenas de regras; priorizar feedback durante o build e medir a validação |
| Checkmarx | Segurança de aplicações; recursos de triagem e correção por IA | Não substituir SAST; futuramente consumir achados e validar correções |
| 316AiCompiler (MVP) | javac + regras AST + recomendações + conector local opcional | Base experimental, ainda muito menor que ferramentas maduras |

Nem IA, nem autofix, nem análise no compilador são novidades isoladamente. O diferencial proposto é o fluxo integrado, local-first, de **detectar → sugerir → comprovar → revisar**, voltado ao ecossistema Java.

## Roadmap

### 0.1 — fundação (implementado)
Java 21, CLI, regras AST, diagnósticos estruturados, modo estrito, testes, contrato de IA e adaptador Ollama opcional.

### 0.2 — formalizar diagnósticos
- IDs estáveis e saídas JSON/SARIF.
- Configuração de regras, severidade e supressões justificadas.
- Mais casos de erro e avisos, fixtures positivas e negativas.
- Integrar Maven/Gradle preservando classpath, módulos e annotation processing quando necessário; considerar javac Plugin.
- Teste real de modelo local e limite de contexto medido.

### 0.3 — correção verificável
- Selecionar somente diagnósticos não resolvidos de forma determinística.
- Enviar trecho mínimo, tipos e contexto relevante a um provedor de IA selecionado.
- Exigir patch estruturado e validar arquivos/intervalos permitidos.
- Aplicar em uma cópia descartável, sem tocar a árvore de trabalho.
- Recompilar, executar testes em sandbox isolado (sem credenciais nem rede por padrão), comparar diagnósticos e gerar diff.
- Só oferecer o patch ao desenvolvedor quando as verificações passarem. Compilação e testes não provam equivalência semântica; revisão humana continua necessária.

### 0.4 — inteligência de projetos Java/Spring
- Regras de arquitetura hexagonal e dependências entre camadas.
- Uso de transações, gerenciamento de recursos e riscos em chamadas remotas.
- Análise de consultas JPA e N+1 como hipótese, confirmada por testes/telemetria.
- Cache incremental por conteúdo, configuração, versão do JDK, modelo e dependências.
- Integração CI com relatório reproduzível, baseline e histórico.

### 0.5 — pesquisa de compilação assistida
- Comparar otimizações propostas com o comportamento de javac e JIT.
- Medir custo e regressões com benchmarks reproduzíveis; não modificar bytecode por IA sem verificação.
- Só considerar frontend/backend próprio se houver justificativa técnica.

## Como iremos provar o diferencial

Um corpus inicial versionado está integrado à esteira [Compiler Comparison](CI.md). Expandiremos com projetos pequenos, casos reais anonimizados e testes de regressão, executados no mesmo JDK e hardware. Comparar javac, Error Prone e 316 nas mesmas entradas e, quando disponíveis, SonarQube e Checkmarx com suas configurações documentadas.

| Métrica | Como medir |
|---|---|
| Precisão dos alertas | Verdadeiros positivos / total de alertas revisados |
| Cobertura | Bugs detectados / bugs conhecidos no corpus |
| Build overhead | Tempo mediano e p95 com e sem a ferramenta |
| Correções compiláveis | Patches que compilam / patches propostos |
| Correções verificadas | Patches que compilam e passam testes / patches propostos |
| Memória | Pico de RSS no mesmo hardware |
| Economia de tokens | Tokens por diagnóstico e por patch verificado; comparar com envio integral |
| Reprodutibilidade | Repetições com os mesmos inputs e configuração |

Não anunciaremos desempenho superior, correções seguras ou taxa de acertos antes de obter evidências. O projeto é uma camada experimental sobre javac e não um novo compilador independente.
