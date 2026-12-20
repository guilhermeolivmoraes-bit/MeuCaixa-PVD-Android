# SPEC.md — Meu Caixa (Fase 1: Refatoração Android MVVM para Kotlin)

## 1. Objetivo e Escopo da Fase 1
Refatorar o aplicativo Android nativo de Ponto de Venda (PDV) **Meu Caixa** (atualmente em Java, API mínima 24 / alvo 34, 100% offline) para **Kotlin idiomático**, mantendo **XML + ViewBinding**, arquitetura **MVVM** e persistência local com **Room**, preservando 100% das funcionalidades existentes e das 19 correções arquiteturais e de usabilidade já implementadas.

- **Dentro do escopo (Fase 1):**
  - Configurar Kotlin, KSP (Room), Coroutines e Lifecycle KTX no Gradle.
  - Migrar incrementalmente todas as camadas de Java para Kotlin (substituindo `ExecutorService` por Coroutines/`Dispatchers.IO` e `LiveData` por `StateFlow`/`SharedFlow` + `sealed interface UiState`).
  - Preservar integralmente o schema do banco Room (v12 com `MIGRATION_11_12`) e todas as correções de integridade, feedback e acessibilidade WCAG 2.1 AA.
  - Criar/manter testes unitários para cálculos financeiros (`BigDecimal`), regras de venda/receita e ViewModels.
- **Fora do escopo (Fase 2 — trabalhos futuros):**
  - Integração com API REST em Java Spring Boot, sincronização offline-first em nuvem, acesso multi-dispositivos e relatórios web.
  - Migração de layouts XML para Jetpack Compose.
  - Integração fiscal ou processamento de pagamentos reais.

---

## 2. Mapa Técnico da Base Atual (Preservar Contrato e Schema)

### 2.1 Camadas e Componentes
- **UI (Single-Activity + Navigation Component):** `MainActivity`, `nav_graph.xml` (`startDestination`: `Welcome` → `SignUp` / `Login` → subgrafo `main_app_nav_graph` com `popUpTo` inclusive).
  - **Destinos da barra inferior (4):** `Dashboard` (Início), `ProductList` (abas **Produtos** e **Insumos**), `NewSale` (Nova Venda / Vender), `Reports` (Relatórios).
  - **Telas secundárias e modais:** `ProductSearch`, `AddEditProduct`, `AddEditIngredient`, `RecipeIngredientsBottomSheet`.
  - **Adapters e máscaras:** `ProductAdapter`, `IngredientAdapter`, `CartAdapter`, `ProductSearchAdapter`, `RecipeIngredientAdapter`, `ProductPagerAdapter`; `MoneyTextWatcher`, `WeightTextWatcher`, `DateMaskTextWatcher`.
- **Estado (7 ViewModels):** `AuthViewModel`, `DashboardViewModel`, `ProductListViewModel`, `AddEditProductViewModel`, `AddEditIngredientViewModel`, `NewSaleViewModel`, `ReportsViewModel`.
- **Regras de Negócio e Repositórios:** `ProductService`, `IngredientService`, `SaleService` (fonte única da regra de fechamento de venda — não duplicar em `SaleRepository`), `ProductRepository`, `IngredientRepository`, `SaleRepository`, `SessionManager`.
- **Dados (Room — `meu_caixa_database`, versão 12 com `MIGRATION_11_12`):**
  - **6 DAOs:** `UserDao`, `ProductDao`, `IngredientDao`, `ProductIngredientDao`, `SaleDao`, `ReportsDao`.
  - **6 Entidades (preservar nomes de tabelas, colunas e FKs):**
    - `users`: `id` (PK), `full_name`, `birth_date`
    - `products`: `id` (PK), `user_id` (FK → `users` CASCADE), `product_name`, `product_price`, `product_stock`, `unit_type`, `is_own_production`, `cost_price`
    - `ingredients`: `id` (PK), `user_id` (FK → `users` CASCADE), `name`, `packagePrice`, `packageQuantity`, `unitOfMeasure`, `current_stock`
    - `product_ingredients`: `product_id` (PK, FK → `products`), `ingredient_id` (PK, FK → `ingredients`), `quantity_used`
    - `sales`: `id` (PK), `user_id` (FK → `users` CASCADE), `date` (epoch ms), `totalPrice`, `totalCost`
    - `sale_items`: `saleId` (PK, FK → `sales`), `productId` (PK, FK → `products`), `productName`, `productPrice`, `costPrice`, `quantity` *(snapshot histórico imutável no momento da venda)*
  - **Persistência monetária:** `BigDecimal` armazenado como `String` no SQLite via `@TypeConverter` (com arredondamento comercial estrito `HALF_UP`).

---

## 3. Requisitos Funcionais (RF)

- **RF01 — Cadastro de usuário:** cadastrar usuário com nome completo e data de nascimento (`SignUpFragment`, `AuthViewModel`, `UserDao`).
- **RF02 — Autenticação e sessão local:** autenticar usuário e manter sessão ativa no dispositivo com opção de trocar usuário (`LoginFragment`, `SessionManager`).
- **RF03 — Cadastro de produto:** cadastrar produto com nome, preço (`BigDecimal`), tipo de unidade (`Unidade (Un)` ou `Peso (Kg/g)`) e estoque (`AddEditProductFragment`, `ProductService`, `ProductDao`).
  - **Produto com estoque zerado (decisão da Etapa 5):** continua na lista de produtos, com o rótulo "Sem estoque", para permitir a reposição. A busca de Nova Venda mostra apenas produtos com estoque. O schema v12 não muda.
  - **Efeito colateral aceito:** antes da Etapa 4, "Excluir" na tela de edição apenas zerava o estoque. Esses produtos antigos voltam a aparecer na lista como "Sem estoque" e podem ser excluídos de fato, se nunca foram vendidos.
- **RF04 — Origem e custo do produto:** distinguir produto de revenda (com custo de aquisição) e produto de produção própria (`AddEditProductFragment`, `Product`).
- **RF05 — Edição e exclusão de produto:** editar produto preservando campos não alterados e excluir mediante confirmação explícita alertando sobre efeito em cascata (`AddEditProductFragment`, `ProductAdapter`, `ProductDao`).
- **RF06 — Cadastro de insumo:** cadastrar insumo com nome, preço da embalagem (`BigDecimal`), quantidade na embalagem, unidade de medida e estoque atual (`AddEditIngredientFragment`, `IngredientService`, `IngredientDao`).
  - **Unidades suportadas:** `un` (ex.: ovo avulso ou cartela com 12/20/30 unidades), peso (`kg` / `g`) e volume (`L` / `ml`, ex.: óleo, leite, essência). A unidade é gravada na coluna existente `ingredients.unitOfMeasure`, sem alterar o schema v12.
  - **Valor legado:** `"Kg/g"`, vazio ou desconhecido é lido como `kg` e regravado como `kg` ao salvar.
  - **Troca de unidade:** bloqueada se o insumo estiver em alguma receita, com a mensagem "Remova o insumo das receitas para mudar a unidade". Fora de receitas, a troca é livre e limpa a quantidade da embalagem e o estoque, pois não há conversão.
- **RF07 — Edição e exclusão de insumo:** editar e excluir insumo cadastrado mediante confirmação explícita (`AddEditIngredientFragment`, `IngredientAdapter`).
- **RF08 — Composição de receita:** associar insumos e quantidades utilizadas a um produto de produção própria sem abandonar o formulário (`RecipeIngredientsBottomSheet`, `ProductIngredientDao`).
  - **Consistência de unidade:** a quantidade utilizada na receita e a baixa de estoque usam a mesma unidade cadastrada no insumo, sem conversão cruzada oculta nesta fase.
- **RF09 — Cálculo proporcional de custo:** calcular custo unitário do produto a partir do custo proporcional dos insumos da receita, alertando se algum insumo estiver sem quantidade de embalagem informada (`SaleService`, `ProductIngredient`, `Ingredient`).
  - **Precisão:** em `packagePrice * quantityUsed / packageQuantity`, multiplicar antes de dividir (ou manter escala intermediária mínima de 6 casas) e aplicar `HALF_UP` (escala 2) apenas no resultado final, para não zerar nem distorcer o custo de insumos em `ml` e `g`.
  - **Testes unitários obrigatórios (Etapa 3):**
    1. Cartela de ovos (`un`): 30 un por `R$ 18,00`, usando 3 un → `R$ 1,80`.
    2. Óleo (`ml`): 900 ml por `R$ 7,20`, usando 100 ml → `R$ 0,80` (não pode distorcer para `R$ 1,00`).
    3. Farinha (`kg` com 3 casas ou `g`): 1 kg por `R$ 6,00`, usando 250 g → `R$ 1,50`, com embalagem e uso na mesma unidade (1,000 e 0,250 `kg`, ou 1000 e 250 `g`).
- **RF10 — Busca incremental de produto:** localizar produto por nome com filtragem incremental e exibição de estoque e preço (`ProductSearchFragment`, `NewSaleViewModel`, `ProductDao`).
- **RF11 — Composição de carrinho:** montar carrinho com múltiplos itens, quantidades ajustáveis e total atualizado em tempo real (`NewSaleFragment`, `CartAdapter`, `NewSaleViewModel`).
- **RF12 — Fechamento de venda atômico:** finalizar venda em transação atômica com baixa automática de estoque de produtos e insumos; se algum item não existir ou resultar em saldo negativo, executar rollback completo e informar o operador preservando o carrinho (`SaleService`, `SaleDao`).
- **RF13 — Resumo de vendas:** consultar total monetário e quantidade de vendas do dia e do mês no Dashboard e em Relatórios (`DashboardViewModel`, `ReportsFragment`, `SaleDao`).
- **RF14 — Apuração de lucro líquido:** consultar lucro líquido do dia e do mês com base nos snapshots de preço e custo salvos em `sale_items` / `sales` (`ReportsViewModel`, `ReportsDao`).
- **RF15 — Tema claro e escuro automático:** alternar automaticamente entre tema claro e escuro via `themes.xml` e `values-night/themes.xml` com tokens semânticos.
- **RF16 — Backup local offline:** exportar cópia de segurança do arquivo SQLite localmente no dispositivo sem depender de internet.
  - **Destino:** acesso na tela Início, usando a tela "Salvar como" do Android (Storage Access Framework), sem permissão adicional.
  - **Formato:** um único arquivo `.sqlite`, com o WAL consolidado. O app só confirma o sucesso depois de verificar a integridade da cópia e reler o arquivo gravado.
  - **Privacidade:** o arquivo contém nome e data de nascimento dos usuários.
  - **Fora da Fase 1:** restaurar um backup pelo app.

### Pendências de Escopo (A confirmar antes de implementar)
- **P15 (Baixo esforço — opcional na Fase 1):** textos de ajuda contextual explicando "Produção Própria", "Custo de Aquisição" e "Qtd. Utilizada (Kg/g ou Un)".
- **P16 (Alto esforço — planejado para Fase 2 com API Spring Boot):** substituir autenticação por data de nascimento por senha com hash criptográfico.

---

## 4. Requisitos de Qualidade / Não Funcionais (RNF) e Não-Regressão

Baseados nas 8 diretrizes da monografia (D1–D8), WCAG 2.1 AA, Heurísticas de Nielsen e padrão `android-mvvm-kotlin`:

- **RNF01 — Feedback explícito em operações financeiras (D1 / P02, P03, P04, P05, P06):**
  - Toda operação que altere estoque ou registro financeiro deve exibir indicador de progresso (`ProgressBar`) durante execução assíncrona e confirmar explicitamente sucesso ou falha (jamais falha silenciosa apenas em `Log.e`).
  - Falha no fechamento de venda abre `AlertDialog` bloqueante e preserva os itens do carrinho.
  - Usar `Snackbar` ancorado (em vez de `Toast`) e `TextInputLayout.setError` diretamente no campo inválido.
- **RNF02 — Proteção contra ações destrutivas e perda de edição (D2 / P01, P14, P18):**
  - Exclusão de produto, insumo ou item da receita exige `AlertDialog` explicando o impacto (incluindo cascata).
  - Formulários ocultam a barra de navegação inferior e pedem confirmação antes de descartar alterações não salvas.
- **RNF03 — Segurança do esquema local (D3 / P17):**
  - Proibido usar `fallbackToDestructiveMigration()`. Toda alteração de banco exige `Migration` versionada explícita (preservando `MIGRATION_11_12`) e funcionamento contínuo do backup local SQLite.
- **RNF04 — Contraste WCAG 2.1 AA nos dois temas (D4 / P09, P10):**
  - Contraste mínimo de 4.5:1 para texto normal e 3:1 para textos grandes, ícones funcionais e bordas em **ambos** os temas (claro e escuro).
  - Proibido usar cores literais hardcoded em código (ex.: `Color.RED`, `Color.GRAY`); usar exclusivamente tokens semânticos em `colors.xml` e `values-night/colors.xml`.
  - No tema claro, a cor primária é `#047857` e a de erro é `#B3261E`, para atingir 4.5:1.
- **RNF05 — Estado desabilitado comunicativo (D5 / P07, P09):**
  - Botões desabilitados devem manter contraste legível (sem apagamento de rótulo) e exibir texto de apoio condicional indicando o que falta preencher.
- **RNF06 — Acessibilidade semântica e alvos tocáveis (D6 / P08):**
  - Todos os elementos gráficos funcionais (ícones, `ImageButton`, `FloatingActionButton`, navegação) devem possuir `contentDescription` descritivo para TalkBack (decorativos com `importantForAccessibility="no"`).
  - Alvos tocáveis mínimos de `48x48dp` com espaçamento mínimo de `8dp` e tipografia tabular (`fontFeatureSettings="tnum"`) em valores monetários.
- **RNF07 — Consistência terminológica e estados vazios (D7 / P11, P12, P13):**
  - Padronizar a terminologia de interface para **"Insumos"** e **"Nova Venda"** em todos os pontos de acesso.
  - Exibir estados vazios consistentes (ícone/ilustração + instrução clara) no carrinho e nas listas de produtos e insumos.
- **RNF08 — Precisão monetária, arquitetura limpa e concorrência (D8):**
  - Usar exclusivamente `BigDecimal` (escala 2, `RoundingMode.HALF_UP`) em entidades, receitas, vendas e relatórios (zero `Double`/`Float`).
  - Zero acesso ao Room na Main Thread: usar Kotlin Coroutines (`Dispatchers.IO`, funções `suspend`, `Flow`) e `withTransaction` / `@Transaction` no Room.
  - Manter lógica de negócio fora de Activities/Fragments e sem duplicação entre `SaleService` e `SaleRepository`.
  - Validar `./gradlew assembleDebug`, `./gradlew testDebugUnitTest` e `./gradlew lintDebug` sem erros ao final de cada etapa.

---

## 5. Ordem Obrigatória de Migração (Bottom-Up)
1. **Etapa 1 — Build Gradle:** adicionar plugin Kotlin Android, KSP (substituindo `annotationProcessor` do Room), Coroutines e Lifecycle KTX; validar build com o código Java atual intacto.
2. **Etapa 2 — Camada de Dados:** migrar `TypeConverter` (`BigDecimal`), as 6 entidades Room, `AppDatabase` (mantendo `MIGRATION_11_12`) e os 6 DAOs (`suspend` / `Flow`).
3. **Etapa 3 — Regras de Negócio e Repositórios:** migrar `SessionManager`, utilitários de backup/máscaras, `ProductRepository`, `IngredientRepository`, `SaleRepository`, `ProductService`, `IngredientService` e `SaleService` (substituindo `ExecutorService` por Coroutines + `withTransaction`).
   - Aplicar a regra de precisão do RF09 na camada de negócio, com os três testes unitários obrigatórios.
4. **Etapa 4 — Camada de Estado:** criar `sealed interface UiState<out T>` e migrar os 7 `ViewModel`s para `viewModelScope` + `StateFlow`/`SharedFlow` com testes unitários.
5. **Etapa 5 — Camada de UI:** migrar os `Adapter`s (`ListAdapter` + `DiffUtil`), `RecipeIngredientsBottomSheet`, os `Fragment`s (coletando fluxos com `repeatOnLifecycle`) e `MainActivity`, preservando XML + ViewBinding.
   - **Unidades de insumo (RF06/RF08):** adicionar seletor de unidade (`un`, `g`, `kg`, `ml`, `L`) no `AddEditIngredientFragment` e adaptar os rótulos de embalagem, estoque e receita (`RecipeIngredientsBottomSheet`) para exibir a unidade do insumo.
   - **Entrada por unidade:** inteira simples para `un`, decimal simples para `g`/`ml` e `WeightTextWatcher` (3 casas) apenas para `kg`/`L`.

---

## 6. Critérios de Aceite End-to-End (Baseados no Roteiro T1–T7)
A refatoração só é considerada concluída quando todos os fluxos abaixo passarem sem regressão (em testes automatizados e validação manual em tema claro e escuro):

- **T1:** Cadastrar o produto "Pão de queijo" com preço `R$ 3,50` e estoque de `20` unidades → persistido corretamente em `BigDecimal`.
- **T2:** Cadastrar o insumo "Polvilho azedo", pacote de `1 kg`, preço `R$ 12,00` e estoque de `2 kg` → persistido corretamente.
- **T3:** Associar `100 g` de "Polvilho azedo" à receita do "Pão de queijo" → associação salva com custo proporcional exato (`R$ 1,20`).
- **T4:** Localizar "Pão de queijo" pela busca incremental → exibido com preço e estoque corretos.
- **T5:** Registrar venda de `3` unidades de "Pão de queijo" → fechamento atômico concluído com total `R$ 10,50`, feedback explícito e baixa correta de estoque (produto e insumo).
- **T6:** Consultar total vendido hoje e lucro líquido do dia na tela de Relatórios → valores exibidos coerentes com a venda registrada.
- **T7:** Editar o preço do "Pão de queijo" para `R$ 4,00` → preço atualizado sem alterar outros campos e sem corromper o valor histórico das vendas já registradas em `sale_items`.
