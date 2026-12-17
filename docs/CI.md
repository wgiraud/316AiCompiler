# Integração contínua e segurança

O 316AiCompiler continua sem dependências de produção. As ferramentas abaixo são isoladas na CI e usam runners padrão do GitHub em um repositório público.

| Workflow/configuração | Execução | O que é verificado |
|---|---|---|
| Java 21 CI | Push, PR | Testes do motor, CLI e geração de bytecode |
| CodeQL Java Security | Push/PR (main/develop), semanal após merge | Análise semântica de segurança com build Java manual e upload à aba Security |
| Gitleaks Secret Scan | Push/PR (main/develop) | Busca por segredos nos commits relevantes ao evento; o histórico disponível é obtido com fetch-depth 0 |
| Actionlint Workflow Validation | Alterações em workflows | Sintaxe e semântica YAML das esteiras |
| Compiler Comparison | Push/PR (main/develop) | Comparação de javac, 316 e referência Error Prone |
| Dependabot | Semanal, após entrar na branch padrão | PRs de atualização para Actions e para a ferramenta de referência, direcionados a develop |

As GitHub Actions de terceiros são fixadas pelo SHA do commit. O Actionlint é baixado em versão definida e tem SHA-256 verificado. O Gitleaks usa versão definida do scanner, não publica comentários nem arquivos SARIF com achados de segredos. Não requer chave de licença para o repositório de conta pessoal. As esteiras usam permissões mínimas de leitura por padrão; CodeQL recebe permissão específica para publicar alertas de segurança.

Alertas CodeQL aparecem no GitHub Security, e não significam automaticamente que um check bloqueia o merge. Configurar status checks obrigatórios e regras de proteção de branch é uma etapa administrativa separada após validar a CI. A configuração do Dependabot e o agendamento semanal do CodeQL só serão ativados quando estes arquivos entrarem na branch padrão.

## Compiler Comparison

O corpus versionado em `comparison/corpus/` contém casos positivos, negativos, erros de sintaxe e tipo, cinco padrões de risco mapeados pelas regras 316 (incluindo DeadException e Throwable personalizado), testes negativos de uso válido, e um alerta intencional (falso positivo potencial).

O manifesto registra expectativas **atuais**, não o que seria ideal. Um caso que passa pode representar uma limitação conhecida. A regra 316-JAVA-003 foi implementada a partir da lacuna DeadException encontrada no relatório anterior. Ela detecta o descarte de construções avulsas de Throwable, não toda criação de uma exceção não lançada.

### Execução local sem Maven, sem IA

```bash
bash scripts/build.sh
python3 scripts/compare_compilers.py
```

Requisitos adicionais: Python 3. São feitos três testes por caso: javac, 316 normal e 316 em modo estrito. O resultado exige paridade de validade sintática/semântica e os IDs esperados das regras atuais. Cada compilação usa uma pasta temporária, sem executar os arquivos compilados.

### Referência Error Prone

Um segundo job resolve o Error Prone 2.51.0 e dependências transitivas em uma pasta isolada por Maven, sem alterar o build do núcleo. Executa o mesmo corpus via plugin do javac; erros de análise do plugin são rebaixados a warnings para comparar achados sem modificar a expectativa de validade Java. O caso DeadException é controle positivo do plugin; outros IDs são observacionais (catálogos diferentes).

```bash
mvn -B -f tools/error-prone/pom.xml \
  org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies \
  -DincludeScope=runtime -DoutputDirectory="$PWD/build/error-prone-deps"
python3 scripts/compare_compilers.py \
  --error-prone-dir build/error-prone-deps --output build/comparison/reference
```

Esse modo exige JDK completo 21 e Maven; a CI usa Temurin 21.

### Relatórios

Os jobs publicam resumo em Markdown na página da execução e artifacts contendo `report.md`, `report.csv`, `report.json` e logs por caso. A duração de processo é registrada em milissegundos, incluindo JVM startup; **não é um benchmark científico**. Para desempenho real, utilizar JMH, aquecimento, várias repetições, hardware controlado e memória medida. Não medir tokens, precisão geral ou equivalência semântica quando não há evidência; esta etapa não usa IA.

## Próximas etapas

- Cobertura com JaCoCo e suíte JUnit conforme a evolução do projeto.
- Jazzer, PIT, JMH e corpus mais amplo de casos rotulados.
- Política de qualidade/proteção de merge e, se elegível, SonarQube Cloud.
- Comparação de correções isoladas, com testes e revisão humana.
