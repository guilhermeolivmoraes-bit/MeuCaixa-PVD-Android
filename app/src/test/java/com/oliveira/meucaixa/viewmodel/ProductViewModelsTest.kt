package com.oliveira.meucaixa.viewmodel

import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.products.AddEditIngredientViewModel
import com.oliveira.meucaixa.viewmodel.products.AddEditProductViewModel
import com.oliveira.meucaixa.viewmodel.products.ProductListViewModel
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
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

    @Test
    fun `custo da receita acompanha inclusao remocao e troca de quantidade`() = runTest {
        val viewModel = productViewModel()
        val naTela = viewModel.totalRecipeCost.observed()

        assertTrue(viewModel.addIngredientToRecipe(ProductIngredient(0, 9, 100.0)))
        assertFalse(viewModel.addIngredientToRecipe(ProductIngredient(0, 9, 500.0)))
        assertEquals(BigDecimal("0.80"), viewModel.recipeCost.value)

        viewModel.removeIngredientFromRecipe(ProductIngredient(0, 9, 100.0))
        viewModel.addIngredientToRecipe(ProductIngredient(0, 9, 200.0))

        assertEquals(listOf("0.00", "0.80", "0.00", "1.60"), naTela.map { it.toPlainString() })
    }

    @Test
    fun `receita gravada nao sobrescreve a edicao em andamento`() = runTest {
        val viewModel = productViewModel()
        viewModel.loadRecipe(listOf(ProductIngredient(1, 9, 100.0)))
        viewModel.loadRecipe(emptyList())
        assertEquals(1, viewModel.recipeIngredients.size)

        viewModel.clearRecipeIngredients()
        assertEquals(BigDecimal("0.00"), viewModel.recipeCost.value)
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
    fun `salvar devolve sucesso ou erro para a tela exibir`() = runTest {
        val viewModel = productViewModel()
        val novo = Product(name = "Pão")
        assertEquals(
            listOf<OperationResult>(OperationResult.Success("Produto salvo com sucesso!")),
            viewModel.saveProduct(novo).observed()
        )
        assertEquals(USER, novo.userId)

        val existente = Product(id = 5)
        `when`(productDao.update(existente)).thenThrow(RuntimeException("disco cheio"))
        assertEquals(
            listOf<OperationResult>(OperationResult.Error("Erro ao salvar o produto.")),
            viewModel.saveProduct(existente).observed()
        )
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

    @Test
    fun `insumo novo interpreta as mascaras e grava kg`() = runTest {
        val viewModel = ingredientViewModel()
        val sucesso = viewModel.saveSuccessEvent.observed()

        viewModel.saveIngredient(null, "Polvilho", "12,00", "1,000", "2,500")

        val insumo = salvo("insert")
        assertEquals(BigDecimal("12.00"), insumo.packagePrice)
        assertEquals(1.0, insumo.packageQuantity, 0.0)
        assertEquals(2.5, insumo.currentStock, 0.0)
        assertEquals("kg", insumo.unitOfMeasure)
        assertEquals(USER, insumo.userId)
        assertEquals(listOf(true), sucesso)
    }

    @Test
    fun `edicao troca a unidade legada e preserva a valida`() = runTest {
        val viewModel = ingredientViewModel()

        viewModel.saveIngredient(Ingredient(id = 3, unitOfMeasure = "Kg/g"), "Farinha", "6,00", "1,000", "")
        assertEquals("kg", salvo("update").unitOfMeasure)
        assertEquals(3L, salvo("update").id)

        viewModel.saveIngredient(oleo, "Óleo", "7,20", "900,000", "")
        assertEquals("ml", salvo("update").unitOfMeasure)
    }

    @Test
    fun `nome vazio e falha ao gravar chegam como erro e nunca como sucesso`() = runTest {
        val viewModel = ingredientViewModel()
        val sucesso = viewModel.saveSuccessEvent.observed()
        val erros = viewModel.saveErrorEvent.observed()
        `when`(ingredientDao.delete(oleo)).thenThrow(RuntimeException())

        viewModel.saveIngredient(null, "", "1,00", "1,000", "")
        viewModel.deleteIngredient(oleo)

        assertEquals(
            listOf("O nome do insumo não pode ser vazio.", "Erro ao deletar do banco de dados."), erros
        )
        assertTrue(sucesso.isEmpty())
    }

    @Test
    fun `carrega o insumo para edicao`() = runTest {
        `when`(ingredientDao.getIngredientById(9)).thenReturn(oleo)
        val viewModel = ingredientViewModel()
        val naTela = viewModel.ingredient.observed()
        assertEquals(UiState.Empty, viewModel.uiState.value)

        viewModel.fetchIngredient(9)

        assertEquals(UiState.Success(oleo), viewModel.uiState.value)
        assertEquals(listOf(oleo), naTela)
    }
}
