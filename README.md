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

## Roadmap

O projeto foi migrado de Java para Kotlin na Fase 1. Os próximos passos previstos são:

- Integração com uma API REST em Spring Boot, com sincronização em nuvem.
- Autenticação com senha protegida por hash.
- Restauração de backup pelo próprio aplicativo.

Os requisitos completos estão em [`SPEC.md`](SPEC.md).
