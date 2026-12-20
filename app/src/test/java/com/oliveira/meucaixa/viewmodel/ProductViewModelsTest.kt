package com.oliveira.meucaixa.viewmodel

import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.products.AddEditIngredientViewModel
import com.oliveira.meucaixa.viewmodel.products.AddEditProductViewModel
import com.oliveira.meucaixa.viewmodel.products.IngredientForm
import com.oliveira.meucaixa.viewmodel.products.ProductForm
import com.oliveira.meucaixa.viewmodel.products.ProductListViewModel
import com.oliveira.meucaixa.viewmodel.products.RecipeInputError
import com.oliveira.meucaixa.viewmodel.products.RecipeLine
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.ArgumentMatchers
import org.mockito.Mockito.`when`

class ProductViewModelsTest : ViewModelTestBase() {

    private val oleo = Ingredient(
        id = 9, name = "Óleo", packagePrice = BigDecimal("7.20"), packageQuantity = 900.0, unitOfMeasure = "ml"
    )

    private fun productViewModel(ingredients: Flow<List<Ingredient>> = flowOf(listOf(oleo))): AddEditProductViewModel {
        `when`(ingredientDao.getAllIngredients(USER)).thenReturn(ingredients)
        return AddEditProductViewModel(application, USER, productService, ingredientService)
    }

    private fun listViewModel(
        products: Flow<List<Product>> = flowOf(emptyList()),
        ingredients: Flow<List<Ingredient>> = flowOf(emptyList())
    ): ProductListViewModel {
        `when`(productDao.getAll(USER)).thenReturn(products)
        `when`(ingredientDao.getAllIngredients(USER)).thenReturn(ingredients)
        return ProductListViewModel(application, USER, productService, ingredientService)
    }

    private fun ingredientViewModel() = AddEditIngredientViewModel(application, USER, ingredientService)

    // --- Produto e receita ---

    private val paoForm = ProductForm(name = "Pão", price = "3,50", costPrice = "1,00", stock = "20")

    private fun AddEditProductViewModel.adicionar(insumo: Ingredient, quantidade: String): RecipeInputError? {
        selectIngredient(insumo)
        return addSelectedIngredient(quantidade)
    }

    private fun receitaGravada(method: String) =
        callsTo(recipeDao, method).last().arguments.filterIsInstance<List<ProductIngredient>>().single()
            .associate { it.ingredientId to it.quantityUsed }

    @Test
    fun `custo da receita acompanha inclusao remocao e troca de quantidade`() = runTest {
        val viewModel = productViewModel()
        val custos = collectStates(viewModel.recipe)

        assertNull(viewModel.adicionar(oleo, "100"))
        assertNull("A escolha é limpa após adicionar", viewModel.selectedIngredient.value)
        viewModel.removeIngredient(9)
        assertNull(viewModel.adicionar(oleo, "200"))

        assertEquals(listOf("0.00", "0.80", "0.00", "1.60"), custos.map { it.totalCost.toPlainString() })
        val linha = viewModel.recipe.value.lines.single()
        assertEquals(RecipeLine(9, "Óleo", 200.0, MeasureUnit.MILLILITER, BigDecimal("1.60"), false), linha)
    }

    @Test
    fun `receita recusa insumo repetido ausente ou sem quantidade valida`() = runTest {
        val viewModel = productViewModel()
        assertEquals(RecipeInputError.NO_INGREDIENT, viewModel.addSelectedIngredient("100"))
        listOf("", "0", "1,2,3").forEach {
            assertEquals(it, RecipeInputError.INVALID_QUANTITY, viewModel.adicionar(oleo, it))
        }
        assertNull(viewModel.adicionar(oleo, "100"))
        assertEquals(RecipeInputError.DUPLICATE, viewModel.adicionar(oleo, "500"))
        assertEquals(100.0, viewModel.recipe.value.lines.single().quantity, 0.0)
    }

    @Test
    fun `quantidade da receita usa a unidade do insumo`() = runTest {
        val legado = Ingredient(id = 1, packagePrice = BigDecimal("12.00"), packageQuantity = 1.0, unitOfMeasure = "Kg/g")
        val ovo = Ingredient(id = 2, packagePrice = BigDecimal("18.00"), packageQuantity = 30.0, unitOfMeasure = "un")
        val viewModel = productViewModel(flowOf(listOf(legado, ovo)))

        viewModel.adicionar(legado, "0,100")
        viewModel.adicionar(ovo, "3")
        assertEquals(RecipeInputError.DUPLICATE, viewModel.adicionar(ovo, "1,5"))

        val linhas = viewModel.recipe.value.lines
        assertEquals(listOf(MeasureUnit.KILOGRAM, MeasureUnit.UNIT), linhas.map { it.unit })
        assertEquals(listOf(BigDecimal("1.20"), BigDecimal("1.80")), linhas.map { it.cost })
    }

    @Test
    fun `insumo sem embalagem custa zero e gera alerta`() = runTest {
        val semEmbalagem = Ingredient(id = 4, packagePrice = BigDecimal("5.00"), unitOfMeasure = "g")
        val viewModel = productViewModel(flowOf(listOf(semEmbalagem)))
        viewModel.adicionar(semEmbalagem, "10")
        assertTrue(viewModel.recipe.value.hasIncompleteCost)
        assertEquals(BigDecimal("0.00"), viewModel.recipe.value.totalCost)
    }

    @Test
    fun `edicao preserva a receita gravada e o custo de compra`() = runTest {
        val gravado = Product(
            id = 5, name = "Pão", price = BigDecimal("3.50"), stock = 1.255, unitType = "kg/g",
            isOwnProduction = true, costPrice = BigDecimal("2.00")
        )
        `when`(productDao.findById(5, USER)).thenReturn(gravado)
        `when`(recipeDao.findIngredientsForProduct(5)).thenReturn(listOf(ProductIngredient(5, 9, 100.0)))
        val viewModel = productViewModel()
        viewModel.load(5)

        val form = (viewModel.uiState.value as UiState.Success).data
        assertEquals("A terceira casa do peso não pode se perder", "1,255", form.stock)
        assertFalse(viewModel.hasUnsavedChanges(form))
        viewModel.save(form.copy(price = "4,00"))

        val salvo = callsTo(productDao, "update").single().getArgument<Product>(0)
        assertEquals(BigDecimal("4.00"), salvo.price)
        assertEquals(1.255, salvo.stock, 0.0)
        assertEquals(BigDecimal("2.00"), salvo.costPrice)
        assertEquals("kg/g", salvo.unitType)
        assertEquals(mapOf(9L to 100.0), receitaGravada("replaceRecipe"))
    }

    @Test
    fun `mudar so a receita conta como alteracao`() = runTest {
        val viewModel = productViewModel()
        assertFalse(viewModel.hasUnsavedChanges(ProductForm()))
        viewModel.adicionar(oleo, "100")
        assertTrue(viewModel.hasUnsavedChanges(ProductForm()))
    }

    @Test
    fun `sem carregar o produto nada e apagado`() = runTest {
        `when`(recipeDao.findIngredientsForProduct(5)).thenThrow(RuntimeException())
        `when`(productDao.findById(5, USER)).thenReturn(Product(id = 5))
        val viewModel = productViewModel()
        viewModel.load(5)
        assertEquals(UiState.Error("Não foi possível carregar o produto."), viewModel.uiState.value)
    }

    @Test
    fun `estado dos insumos cobre vazio e erro`() = runTest {
        assertEquals(UiState.Empty, productViewModel(flowOf(emptyList())).ingredients.value)
        assertEquals(
            UiState.Error("Não foi possível carregar os insumos."),
            productViewModel(flow { throw IllegalStateException() }).ingredients.value
        )
    }

    @Test
    fun `salvar informa sucesso ou erro e libera o botao apos erro`() = runTest {
        val viewModel = productViewModel()
        val resultados = collectEvents(viewModel.results)
        viewModel.adicionar(oleo, "100")
        viewModel.save(paoForm)

        val novo = callsTo(productDao, "insert").single().getArgument<Product>(0)
        assertEquals(USER, novo.userId)
        assertEquals(BigDecimal("1.00"), novo.costPrice)
        assertEquals("un", novo.unitType)
        assertEquals(mapOf(9L to 100.0), receitaGravada("insertAll"))
        assertEquals(listOf<OperationResult>(OperationResult.Success("Produto salvo com sucesso!")), resultados)

        val comErro = productViewModel()
        val erros = collectEvents(comErro.results)
        `when`(recipeDao.insertAll(emptyList())).thenThrow(RuntimeException("disco cheio"))
        comErro.save(paoForm)
        assertEquals(listOf<OperationResult>(OperationResult.Error("Erro ao salvar o produto.")), erros)
        assertFalse(comErro.isSubmitting.value)
    }

    @Test
    fun `produto incompleto ou com estoque invalido nao e gravado`() = runTest {
        val invalidos = listOf(
            paoForm.copy(name = " "), paoForm.copy(price = "0,00"), paoForm.copy(stock = ""),
            paoForm.copy(stock = "1,5"), paoForm.copy(stock = "1,2,3", isSoldByWeight = true)
        )
        invalidos.forEach { productViewModel().save(it) }
        assertTrue(callsTo(productDao, "insert").isEmpty())
        assertTrue("Estoque zero é permitido", paoForm.copy(stock = "0").isValid)
    }

    // --- Lista ---

    @Test
    fun `lista expoe carregando sucesso vazio e erro`() = runTest {
        val pao = Product(id = 1)
        val viewModel = listViewModel(products = flowOf(listOf(pao)))
        assertEquals(UiState.Loading, viewModel.products.value)
        assertEquals(UiState.Success(listOf(pao)), collectStates(viewModel.products).last())
        assertEquals(UiState.Empty, collectStates(viewModel.ingredients).last())

        val comErro = listViewModel(products = flow { throw IllegalStateException() })
        assertEquals(UiState.Error("Não foi possível carregar os produtos."), collectStates(comErro.products).last())
    }

    @Test
    fun `produto vendido nao e excluido`() = runTest {
        val viewModel = listViewModel()
        val resultados = collectEvents(viewModel.deletionResults)
        `when`(productDao.hasSales(1)).thenReturn(true)

        viewModel.deleteProduct(Product(id = 1))
        assertEquals(
            listOf<OperationResult>(OperationResult.Error("Produto com vendas registradas não pode ser excluído")),
            resultados
        )
        assertTrue(callsTo(productDao, "deleteById").isEmpty())

        viewModel.deleteProduct(Product(id = 2))
        assertTrue(resultados.last() is OperationResult.Success)
        assertEquals(1, callsTo(productDao, "deleteById").size)
    }

    // --- Insumo ---

    private fun salvo(method: String) = callsTo(ingredientDao, method).last().getArgument<Ingredient>(0)

    private val polvilho = IngredientForm("Polvilho", "12,00", "1,000", "2,500", MeasureUnit.KILOGRAM)

    private suspend fun cadastrar(insumo: Ingredient, emReceita: Boolean = false) {
        `when`(ingredientDao.getIngredientById(insumo.id)).thenReturn(insumo)
        `when`(ingredientDao.isUsedInRecipe(insumo.id)).thenReturn(emReceita)
    }

    @Test
    fun `insumo novo interpreta as mascaras e comeca em kg`() = runTest {
        val viewModel = ingredientViewModel()
        val resultados = collectEvents(viewModel.results)
        assertEquals(MeasureUnit.KILOGRAM, viewModel.unit.value)

        viewModel.save(polvilho)

        val insumo = salvo("insert")
        assertEquals(BigDecimal("12.00"), insumo.packagePrice)
        assertEquals(1.0, insumo.packageQuantity, 0.0)
        assertEquals(2.5, insumo.currentStock, 0.0)
        assertEquals("kg", insumo.unitOfMeasure)
        assertEquals(USER, insumo.userId)
        assertEquals(listOf<OperationResult>(OperationResult.Success("Insumo salvo com sucesso!")), resultados)
    }

    @Test
    fun `cada unidade e gravada com o valor digitado`() = runTest {
        mapOf(
            MeasureUnit.UNIT to 30.0, MeasureUnit.GRAM to 30.0, MeasureUnit.MILLILITER to 30.0,
            MeasureUnit.KILOGRAM to 0.03, MeasureUnit.LITER to 0.03
        ).forEach { (unidade, esperado) ->
            ingredientViewModel().save(IngredientForm("X", "1,00", "30", "", unidade))
            assertEquals(unidade.symbol, salvo("insert").unitOfMeasure)
            assertEquals(esperado, salvo("insert").packageQuantity, 0.0)
            assertEquals(0.0, salvo("insert").currentStock, 0.0)
        }
    }

    @Test
    fun `unidade legada abre e e regravada como kg mesmo em receita`() = runTest {
        cadastrar(Ingredient(id = 3, name = "Farinha", packageQuantity = 1.0, unitOfMeasure = "Kg/g"), emReceita = true)
        val viewModel = ingredientViewModel()
        viewModel.load(3)

        val form = (viewModel.uiState.value as UiState.Success).data
        assertEquals(MeasureUnit.KILOGRAM, form.unit)
        assertEquals("1,000", form.packageQuantity)
        viewModel.save(form.copy(price = "6,00"))

        assertEquals("kg", salvo("update").unitOfMeasure)
        assertEquals(3L, salvo("update").id)
    }

    @Test
    fun `unidade fica bloqueada com o insumo em receita`() = runTest {
        cadastrar(oleo, emReceita = true)
        val viewModel = ingredientViewModel()
        val resultados = collectEvents(viewModel.results)
        viewModel.load(9)

        assertTrue(viewModel.isUnitLocked.value)
        assertFalse(viewModel.selectUnit(MeasureUnit.LITER))
        assertEquals(MeasureUnit.MILLILITER, viewModel.unit.value)

        // Mesmo que a tela deixasse passar, o Service recusa e a tela pode tentar de novo.
        viewModel.save(IngredientForm("Óleo", "7,20", "0,900", "", MeasureUnit.LITER))
        assertEquals(
            listOf<OperationResult>(OperationResult.Error("Remova o insumo das receitas para mudar a unidade")),
            resultados
        )
        assertTrue(callsTo(ingredientDao, "update").isEmpty())
        assertFalse(viewModel.isSubmitting.value)
    }

    @Test
    fun `fora de receitas a unidade pode mudar`() = runTest {
        cadastrar(oleo)
        val viewModel = ingredientViewModel()
        viewModel.load(9)

        assertTrue(viewModel.selectUnit(MeasureUnit.LITER))
        assertFalse("Repetir a escolha não limpa os campos", viewModel.selectUnit(MeasureUnit.LITER))
        viewModel.save(IngredientForm("Óleo", "7,20", "0,900", "", MeasureUnit.LITER))

        assertEquals("L", salvo("update").unitOfMeasure)
        assertEquals(0.9, salvo("update").packageQuantity, 0.0)
    }

    @Test
    fun `formulario incompleto ou invalido nao e gravado`() = runTest {
        val invalidos = listOf(
            polvilho.copy(name = " "), polvilho.copy(price = "0,00"), polvilho.copy(packageQuantity = "0,000"),
            polvilho.copy(packageQuantity = ""), polvilho.copy(packageQuantity = "1,5", unit = MeasureUnit.UNIT),
            polvilho.copy(packageQuantity = "900", stock = "1,2,3", unit = MeasureUnit.GRAM)
        )
        invalidos.forEach {
            assertFalse(it.toString(), it.isValid)
            ingredientViewModel().save(it)
        }
        assertTrue(callsTo(ingredientDao, "insert").isEmpty())
    }

    @Test
    fun `so pede confirmacao para sair se algo mudou`() = runTest {
        cadastrar(oleo)
        val viewModel = ingredientViewModel()
        assertFalse(viewModel.hasUnsavedChanges(IngredientForm()))
        viewModel.load(9)

        val form = (viewModel.uiState.value as UiState.Success).data
        assertFalse(viewModel.hasUnsavedChanges(form))
        assertFalse("Separador de milhar não é alteração", viewModel.hasUnsavedChanges(form.copy(price = "0.007,20")))
        assertTrue(viewModel.hasUnsavedChanges(form.copy(stock = "1")))
    }

    @Test
    fun `unidade escolhida sobrevive a recriacao do app`() = runTest {
        cadastrar(oleo)
        val viewModel = ingredientViewModel()
        viewModel.load(9, restoredUnit = MeasureUnit.GRAM)
        assertEquals(MeasureUnit.GRAM, viewModel.unit.value)
    }

    @Test
    fun `falha ao carregar ou excluir chega como erro`() = runTest {
        val viewModel = ingredientViewModel()
        val resultados = collectEvents(viewModel.results)
        `when`(ingredientDao.delete(anyIngredient())).thenThrow(RuntimeException())

        viewModel.load(404)
        viewModel.delete()

        assertEquals(UiState.Error("Não foi possível carregar o insumo."), viewModel.uiState.value)
        assertEquals(listOf<OperationResult>(OperationResult.Error("Erro ao excluir o insumo.")), resultados)
    }

    private fun anyIngredient(): Ingredient = ArgumentMatchers.any(Ingredient::class.java) ?: Ingredient()
}
