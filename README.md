# 316AiCompiler

Compilador Java aumentado por análise semântica e IA — projeto experimental.

O objetivo é reduzir erros durante o desenvolvimento, com feedback explicável e verificável. O MVP usa o **javac do JDK 21** como backend; não é um compilador Java independente nem substitui ferramentas de segurança.

## MVP 0.1.0

- Compilação de arquivos Java e diretórios em bytecode JVM real.
- Diagnósticos estruturados: código da regra, severidade, arquivo, linha, coluna e recomendação.
- Regras próprias através da AST e tipos resolvidos, sem expressões regulares no código-fonte.
- Modo estrito: bloqueia a geração se houver erros ou alertas detectados antes do bytecode.
- IA Ollama opcional, com um único prompt limitado e deduplicado; sem API externa obrigatória.
- Testes automatizados sem dependências de terceiros.

## Começando na VM Ubuntu

Requisitos: JDK 21, Bash e Git. Não precisa de Spring, banco de dados, Docker, Maven ou GPU para o núcleo.

```bash
git clone https://github.com/wgiraud/316AiCompiler.git
cd 316AiCompiler
git switch develop # Enquanto o PR inicial não estiver integrado à main
bash scripts/test.sh
bash scripts/build.sh
java -jar build/316aicompiler.jar examples
```

Após a integração do PR inicial, também será possível executar a partir da main.

Exemplo de saída:

```text
[WARNING] 316-JAVA-001 .../Comparison.java:3:16
  Comparação de Strings por identidade, não pelo conteúdo.
  Sugestão: Se a intenção é comparar conteúdo, use Objects.equals(a, b); negue o resultado para !=.
Compilação concluída: build/compiled
```

Execute o bytecode (somente código de confiança):

```bash
java -cp build/compiled Comparison
# false: objetos String diferentes, apesar de terem o mesmo conteúdo
```

Modo estrito (retorno 1 por alertas; use um diretório novo para evitar classes antigas):

```bash
java -jar build/316aicompiler.jar --strict --out build/strict examples
```

Classpath explícito para dependências:

```bash
java -jar build/316aicompiler.jar --out build/app --classpath 'libs/*' src/main/java
```

### IA experimental (opcional)

Instale Ollama separadamente, inicie o servidor local e selecione um modelo pequeno já disponível localmente. Em um notebook com 8 GB, comece com modelos pequenos quantizados; consumo real depende do modelo e da memória livre.

```bash
java -jar build/316aicompiler.jar --ai SEU_MODELO_LOCAL examples
```

O adaptador invoca `ollama run` apontando para 127.0.0.1:11434, com timeout de 60 segundos. Use um modelo baixado localmente e desabilite recursos de nuvem no seu Ollama se precisar de isolamento. Ele omite caminhos explícitos e arquivos completos do prompt, mas mensagens do compilador podem conter símbolos e fragmentos de código. Nunca envie dados confidenciais sem revisar o ambiente.

A resposta é **sugestão não verificada**, nunca determina a aprovação do build e não modifica arquivos. Ausência ou erro do Ollama não muda o resultado original da compilação. O núcleo funciona offline e com zero tokens de IA quando `--ai` não é informado.

### Códigos de saída

| Código | Resultado |
|---|---|
| 0 | Bytecode gerado |
| 1 | Erro de compilação ou alerta bloqueado pelo modo estrito |
| 2 | Erro de uso/configuração |

### Regras atuais

| ID | Regra | Severidade |
|---|---|---|
| 316-JAVA-001 | Operadores == ou != com dois operandos String | Warning |
| 316-JAVA-002 | Catch sem instruções (inclusive se contiver só comentários) | Warning |
| 316-JAVA-003 | Construção avulsa de Throwable cujo resultado é descartado | Warning |

São indícios de problemas, não provas de bugs: identidade de referência, exceções ignoradas ou construções descartadas podem ser intencionais. Um construtor personalizado pode ter efeitos colaterais.

## Aprenda o compilador

O [guia técnico e exercícios](docs/COMPILER-GUIDE.md) explica o javac, as ASTs, a resolução de tipos, o motor, as regras, a IA e a nova regra 316-JAVA-003, inclusive uma demonstração com bytecode.

## Arquitetura

```mermaid
flowchart TD
  A[Arquivos .java] --> B[javac: parse e análise de tipos]
  B --> C{Erros?}
  C -->|Sim| F[Diagnósticos]
  C -->|Não| D[Regras 316 sobre AST]
  D --> E{Política de build}
  E -->|Aprovado| G[Bytecode JVM]
  E -->|Bloqueado| F
  G --> F
  F --> H[CLI]
  F -. Opcional .-> I[Ollama: sugestões]
```

```text
src/main/java/br/com/ai316/compiler/
  Main.java   # CLI e códigos de saída
  core/       # Orquestração, diagnósticos e política de compilação
  rules/      # Regras semânticas extensíveis
  ai/         # Contrato AiAdvisor e adaptador local
src/test/     # Testes determinísticos
examples/     # Casos didáticos
scripts/      # Build e testes
docs/         # Estratégia, roadmap e métricas
```

## Diferencial que queremos construir

O mercado já oferece análise estática, autofix e IA. Nosso objetivo não é apenas gerar uma sugestão: é **validá-la com evidências**, antes de permitir que ela chegue ao repositório.

Leia [estratégia e roadmap](docs/ROADMAP.md) para a comparação com javac, Error Prone, SonarQube e Checkmarx.

## Integração contínua e Compiler Comparison

Além do Java 21 CI, o projeto inclui CodeQL, Gitleaks, Actionlint e configuração do Dependabot. A esteira **Compiler Comparison** compara o mesmo corpus versionado com javac, 316AiCompiler nos modos normal e estrito e, em um job separado, Error Prone.

```bash
bash scripts/build.sh
python3 scripts/compare_compilers.py
```

Os relatórios CSV, JSON e Markdown são publicados como artifacts pela CI. Consulte [esteiras, metodologia e execução com Error Prone](docs/CI.md).

## Limites do MVP

- Java 21, arquivos locais, sem integração automática Maven/Gradle ou resolução de dependências.
- Annotation processors desativados (`-proc:none`): Lombok, MapStruct e outros precisam de integração futura.
- Não executa código compilado, não é sandbox de segurança e não analisa fluxo interprocedural.
- Diretório de saída não é limpo automaticamente; use um diretório novo por build se precisar evitar classes antigas. A geração não é uma transação atômica.
- Sem alterações automáticas, benchmark controlado, garantia de cobertura de segurança ou garantia de correção semântica fornecida pela IA. A comparação inicial registra somente tempos de processo e um corpus pequeno.
- Integração Ollama real precisa ser validada na VM; os testes não exigem um modelo.

## Referências

- [JavaCompiler API (Java 21)](https://docs.oracle.com/en/java/javase/21/docs/api/java.compiler/javax/tools/JavaCompiler.html)
- [Error Prone](https://errorprone.info/)
- [SonarQube AI CodeFix](https://docs.sonarsource.com/sonarqube-server/project-administration/ai-features/enable-ai-codefix)
- [Checkmarx AI Triage & Remediation](https://docs.checkmarx.com/en/34965-717484-ai-triage---remediation.html)
