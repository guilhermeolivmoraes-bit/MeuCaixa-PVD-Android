# CLAUDE.md — Meu Caixa (Android PDV)

## Contexto e Escopo da Fase 1
Aplicativo Android nativo de Ponto de Venda (PDV) e controle de estoque/caixa desenvolvido inicialmente em Java + XML + MVVM + Room.

- **Objetivo exclusivo desta fase:** refatorar a base existente de **Java para Kotlin idiomático**, mantendo **XML + ViewBinding**, arquitetura **MVVM** e persistência local offline com **Room**.
- **Fora de escopo nesta fase:** integração com backend Spring Boot, Retrofit, autenticação remota ou migração de XML para Jetpack Compose.

## Skills e Documentos Obrigatórios
- Seguir exclusivamente as skills globais **`android-mvvm-kotlin`** e **`ui-wcag-nielsen`** (ignorar a skill `android-mvvm-java` neste repositório).
- Antes de planejar ou alterar qualquer camada, ler obrigatoriamente o arquivo **`SPEC.md`** na raiz do projeto e validar os Requisitos Funcionais (RF) e Não Funcionais (RNF) impactados.

## Regras de Refatoração Segura
1. **Migração incremental (bottom-up):** avançar sempre nesta ordem — (1) Gradle/Kotlin/KSP/Coroutines, (2) Entities/TypeConverters/DAOs, (3) Repositories, (4) ViewModels (`StateFlow` + `sealed interface UiState`), (5) Adapters, Fragments e Activities.
2. **Um passo compilável por vez:** nunca converter o projeto inteiro de uma só vez; compilar e validar testes após cada módulo/camada migrada.
3. **Preservar o schema do banco:** manter nomes de tabelas, colunas e integridade do Room para não quebrar dados existentes sem justificativa documentada.
4. **Rigor financeiro e de UI:** valores monetários apenas em `BigDecimal` (ou `Long` em centavos), operações multi-tabela com `@Transaction` e ajustes em XML apenas para cumprir WCAG 2.1 AA / Nielsen descritos no `SPEC.md`.

## Comandos de Validação Obrigatórios
Executar após cada etapa de migração antes de considerar a tarefa concluída:
- Build debug: `./gradlew assembleDebug`
- Testes unitários: `./gradlew testDebugUnitTest`
- Lint e acessibilidade: `./gradlew lintDebug`
