# Meu Caixa — PDV Android

![Meu Caixa: tela de Relatórios nos temas claro e escuro, com vendas e lucro líquido do dia e do mês](docs/images/meu-caixa-relatorios.png)

Aplicativo de Ponto de Venda (PDV) simples para pequenos comerciantes e feirantes, desenvolvido em **Kotlin** com arquitetura **MVVM** e **Room**.

## Funcionalidades

- **Cadastro e sessão local** de usuários.
- **Produtos** de revenda (com custo de aquisição) ou de produção própria, vendidos por unidade ou por peso.
- **Insumos** em `un`, `g`, `kg`, `ml` ou `L`, com preço e quantidade da embalagem e estoque atual.
- **Receitas**: associa insumos a um produto e calcula o custo unitário de forma proporcional.
- **Nova Venda** com busca incremental, carrinho e fechamento atômico: o estoque de produtos e insumos é baixado em uma única transação, e o carrinho é preservado se algo falhar.
- **Início e Relatórios** com total vendido, quantidade de vendas e lucro líquido do dia e do mês.
- **Backup local** do banco SQLite pelo seletor "Salvar como" do Android.
- **Tema claro e escuro** automático, com contraste WCAG 2.1 AA e suporte ao TalkBack.

## Tecnologias

| Camada | Tecnologia |
| --- | --- |
| Linguagem | Kotlin |
| Interface | XML + ViewBinding, Material Components, Navigation Component (Single-Activity) |
| Estado | ViewModel + `StateFlow` / `SharedFlow` com `sealed interface UiState` |
| Concorrência | Kotlin Coroutines (`viewModelScope`, `Dispatchers.IO`, `Flow`) |
| Persistência | Room com KSP, migrações versionadas e transações (`withTransaction`) |
| Valores monetários | `BigDecimal` com escala 2 e `RoundingMode.HALF_UP` |
| Testes | JUnit 4, Mockito, kotlinx-coroutines-test |

- **SDK:** mínimo 24 (Android 7.0), alvo e compilação 34.
- **Build:** Android Gradle Plugin 9 com Kotlin embutido.

## Arquitetura

```
app/src/main/java/com/oliveira/meucaixa/
├── model/
│   ├── entity/       # Entidades Room e modelos de domínio
│   ├── dao/          # DAOs com funções suspend e Flow
│   ├── repository/   # AppDatabase, conversores e repositórios
│   ├── service/      # Regras de negócio (produto, insumo, venda e custo de receita)
│   ├── manager/      # Sessão e backup
│   └── util/         # Dinheiro, quantidades e períodos
├── viewmodel/        # ViewModels por funcionalidade e UiState
└── view/             # Activity, Fragments, Adapters e máscaras de entrada
```

O fluxo segue o padrão MVVM: os Fragments coletam o estado dos ViewModels com `repeatOnLifecycle`; os ViewModels chamam os serviços e repositórios; e o Room é acessado sempre fora da thread principal.

## Como executar

Pré-requisitos: Android Studio recente e JDK 17 ou superior.

```bash
git clone https://github.com/guilhermeolivmoraes-bit/MeuCaixa-PVD-Android.git
cd MeuCaixa-PVD-Android
./gradlew assembleDebug
```

Para instalar em um aparelho ou emulador conectado:

```bash
./gradlew installDebug
```

## Validação

```bash
./gradlew testDebugUnitTest   # testes unitários
./gradlew lintDebug           # lint e acessibilidade
```

## Contexto acadêmico

O Meu Caixa nasceu como objeto de um projeto de extensão da Universidade do Estado de Mato Grosso (UNEMAT), Campus de Alto Araguaia, voltado ao desenvolvimento de soluções para comunidades locais. O público-alvo são pequenos comerciantes e feirantes da região.

O aplicativo também é o estudo de caso do Trabalho de Conclusão de Curso do autor no Bacharelado em Ciência da Computação, aprovado em dezembro de 2026 e orientado pelo Prof. Me. Wesley Barbosa Thereza. A monografia avaliou a usabilidade e a acessibilidade da versão em Java, com as heurísticas de Nielsen e a WCAG 2.1, e propôs as recomendações que guiaram a refatoração.

A monografia completa está disponível em [`docs/monografia-meu-caixa-2026.pdf`](docs/monografia-meu-caixa-2026.pdf) (PDF, 55 páginas).

Para citar o trabalho (ABNT):

> MORAES, Guilherme Oliveira. **Diretrizes de UX/UI design e avaliação de usabilidade aplicadas a sistemas móveis de ponto de venda (PDV)**: estudo de caso do aplicativo Meu Caixa. 2026. 55 f. Trabalho de Conclusão de Curso (Bacharelado em Ciência da Computação) – Universidade do Estado de Mato Grosso, Alto Araguaia, 2026.

### Histórico do desenvolvimento

- **Versão original em Java:** desenvolvida com o auxílio do Gemini, usando MVVM, LiveData e Room.
- **Refatoração para Kotlin:** feita com o auxílio do Claude (Claude Code), em etapas incrementais. Os requisitos foram definidos no [`SPEC.md`](SPEC.md), tendo a monografia como referência, e as regras de trabalho estão no [`CLAUDE.md`](CLAUDE.md).

## Roadmap

O projeto foi migrado de Java para Kotlin na Fase 1. Os próximos passos previstos são:

- Integração com uma API REST em Spring Boot, com sincronização em nuvem.
- Autenticação com senha protegida por hash.
- Restauração de backup pelo próprio aplicativo.

Os requisitos completos estão em [`SPEC.md`](SPEC.md).
