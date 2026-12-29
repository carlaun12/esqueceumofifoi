package com.esqueceu.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

class ShoppingSyncUiTest {

    @get:Rule
    val compose = createComposeRule()

    private fun seed() = ShoppingData(
        lists = listOf(
            ShoppingList(id = "mercado", name = "Mercado"),
            ShoppingList(id = "viagem", name = "Viagem")
        ),
        items = listOf(
            ShoppingItem(id = "i1", listId = "mercado", name = "Arroz", quantity = BigDecimal.ONE,
                unit = "un", priceCents = 500, note = "", link = "", purchased = false),
            ShoppingItem(id = "i2", listId = "viagem", name = "Mochila", quantity = BigDecimal.ONE,
                unit = "un", priceCents = null, note = "", link = "", purchased = false)
        )
    )

    private fun searchField() = compose.onNode(hasSetTextAction(), useUnmergedTree = true)

    private fun openNewList() {
        compose.onNodeWithTag("lists-carousel").performScrollToIndex(3)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Nova lista").performClick()
        compose.waitForIdle()
    }

    @Test
    fun remotoAtualizaItemSemPerderBusca() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        searchField().performTextInput("Arroz")
        compose.waitForIdle()

        remote = remote.copy(items = remote.items.map { if (it.id == "i1") it.copy(name = "Arroz Integral") else it })
        compose.waitForIdle()

        searchField().assertTextContains("Arroz")
        compose.onNodeWithText("Arroz Integral").assertExists()
    }

    @Test
    fun remotoRemoveListaSelecionadaSemCrash() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("collection-mercado").assertIsSelected()
        compose.onAllNodesWithText("Arroz").onLast().assertExists()
        compose.onNodeWithText("Mochila").assertDoesNotExist()

        remote = remote.copy(
            lists = remote.lists.filterNot { it.id == "mercado" },
            items = remote.items.filterNot { it.listId == "mercado" }
        )
        compose.waitForIdle()

        compose.onNodeWithText("Mochila").assertExists()
        compose.onNodeWithText("Pendentes 1").assertExists()
        compose.onNodeWithText("Comprados 0").assertExists()
        compose.onNodeWithTag("lists-carousel").performScrollToIndex(0)
        compose.waitForIdle()
        compose.onNodeWithTag("collection-all").assertIsSelected()
        compose.onNodeWithText("Buscar item").assertExists()
        assertTrue("lista removida nao deve permanecer selecionada", remote.lists.none { it.id == "mercado" })
    }

    @Test
    fun itemRemotoRemovidoComEditorAbertoNaoRessuscita() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Arroz").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Os detalhes fazem diferença.").assertExists()

        remote = remote.copy(items = remote.items.filterNot { it.id == "i1" })
        compose.waitForIdle()

        compose.onNodeWithText("Os detalhes fazem diferença.").assertDoesNotExist()
        compose.onNodeWithText("Arroz").assertDoesNotExist()
    }

    @Test
    fun marcarItemAtualizaCardAbasRodapeEFiltro() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Minhas listas").assertExists()
        compose.onNodeWithTag("collection-mercado").assertTextContains("1 pendente", substring = true)
        compose.onNodeWithText("Pendentes 1").assertExists()
        compose.onNodeWithText("Comprados 0").assertExists()
        compose.onNodeWithText("Adicionar ao mercado").assertExists()

        compose.onNodeWithContentDescription("Marcar Arroz como comprado").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Pendentes 0").assertExists()
        compose.onNodeWithText("Comprados 1").assertExists()
        compose.onNodeWithTag("collection-mercado").assertTextContains("0 pendentes", substring = true)
        assertTrue("compra deve ser persistida", remote.items.first { it.id == "i1" }.purchased)

        compose.onNodeWithText("Comprados 1").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Arroz").onLast().assertExists()
        compose.onNodeWithText("Mochila").assertDoesNotExist()
        compose.onNodeWithContentDescription("Desmarcar Arroz").assertExists()
    }

    @Test
    fun buscaTemPilulaContextualLimparEAjustesDeOrdenacao() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Buscar no mercado").assertExists()
        searchField().performTextInput("Arroz")
        compose.waitForIdle()
        compose.onAllNodesWithText("Arroz").onLast().assertExists()
        compose.onNodeWithText("Mochila").assertDoesNotExist()

        compose.onNodeWithContentDescription("Limpar busca").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Arroz").onLast().assertExists()

        compose.onNodeWithTag("nav-settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Ordenação dos itens").assertExists()
        compose.onNodeWithText("Nome (A–Z)").assertExists()
        compose.onNodeWithText("Menor preço").assertExists()
        compose.onNodeWithText("Maior preço").assertExists()
        compose.onNodeWithText("Ordem original").assertIsSelected()
    }

    @Test
    fun ordenarPorNomeReordenaListaPelaTelaDeAjustes() {
        val data = ShoppingData(
            lists = listOf(ShoppingList(id = "m", name = "Mercado")),
            items = listOf(
                ShoppingItem(id = "z", listId = "m", name = "Zebra", priceCents = 100),
                ShoppingItem(id = "a", listId = "m", name = "Abacate"),
            )
        )
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = data, onChange = { _, _ -> true })
            }
        }
        compose.waitForIdle()

        val zebraBefore = compose.onNodeWithText("Zebra").fetchSemanticsNode().boundsInRoot.top
        val abacateBefore = compose.onNodeWithText("Abacate").fetchSemanticsNode().boundsInRoot.top
        assertTrue("ordem inicial deve manter Zebra antes de Abacate", zebraBefore < abacateBefore)

        compose.onNodeWithTag("nav-settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Nome (A–Z)").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("nav-lists").performClick()
        compose.waitForIdle()

        val zebraAfter = compose.onNodeWithText("Zebra").fetchSemanticsNode().boundsInRoot.top
        val abacateAfter = compose.onNodeWithText("Abacate").fetchSemanticsNode().boundsInRoot.top
        assertTrue("ordenar por nome deve colocar Abacate antes de Zebra", abacateAfter < zebraAfter)
    }

    @Test
    fun homeTemCarrosselMercadoCasaTudoCriarListaECamposContextuais() {
        var remote by mutableStateOf(sampleData())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Minhas listas").assertExists()
        compose.onNodeWithTag("collection-mercado").assertIsSelected()
        compose.onNodeWithTag("collection-mercado").assertTextContains("2 pendentes", substring = true)
        compose.onNodeWithTag("collection-mercado").assertTextContains("R$ 60,29", substring = true)
        compose.onNodeWithTag("collection-casa").assertExists()
        val mercadoBounds = compose.onNodeWithTag("collection-mercado").fetchSemanticsNode().boundsInRoot
        val casaBounds = compose.onNodeWithTag("collection-casa").fetchSemanticsNode().boundsInRoot
        assertTrue("Mercado deve ficar antes de Casa no carrossel", mercadoBounds.left < casaBounds.left)

        compose.onNodeWithText("Buscar no mercado").assertExists()
        compose.onNodeWithText("Pendentes 2").assertIsSelected()
        compose.onNodeWithText("Comprados 1").assertExists()
        compose.onNodeWithText("Adicionar ao mercado").assertExists()

        compose.onNodeWithText("Banana prata").assertExists()
        compose.onNodeWithText("Café em grãos").assertExists()
        compose.onNodeWithText("1,5 kg").assertExists()
        compose.onNodeWithText("2 pacotes").assertExists()

        compose.onNodeWithTag("collection-casa").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Buscar na casa").assertExists()
        compose.onNodeWithText("Adicionar à casa").assertExists()
        compose.onNodeWithText("Luminária de mesa").assertExists()

        compose.onNodeWithTag("lists-carousel").performScrollToIndex(0)
        compose.waitForIdle()
        compose.onNodeWithTag("collection-all").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Buscar item").assertExists()
        compose.onNodeWithText("Adicionar item").assertExists()

        compose.onNodeWithTag("lists-carousel").performScrollToIndex(4)
        compose.waitForIdle()
        compose.onNodeWithTag("new-list-card").assertExists()
        compose.onNodeWithContentDescription("Nova lista").assertExists()
    }

    @Test
    fun resumoMostraTotaisReaisEAjustesAlternaTemaEOrdenacao() {
        var remote by mutableStateOf(sampleData())
        var dark by mutableStateOf(false)
        compose.setContent {
            EsqueceuTheme(darkTheme = dark) {
                SyncedShoppingApp(
                    data = remote,
                    onChange = { _, next -> remote = next; true },
                    onThemeToggle = { dark = !dark },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("nav-summary").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Totais de todas as listas").assertExists()
        compose.onNodeWithText("R$ 3.359,29").assertExists()
        compose.onNodeWithText("R$ 10,98").assertExists()
        compose.onNodeWithText("R$ 3.370,27").assertExists()
        compose.onNodeWithTag("summary-list-mercado").assertExists()
        compose.onNodeWithTag("summary-list-casa").assertExists()

        compose.onNodeWithTag("nav-settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Tema escuro").assertExists()
        compose.onNodeWithContentDescription("Usar tema escuro").performClick()
        compose.waitForIdle()
        assertTrue("tema deve alternar para escuro", dark)
        compose.onNodeWithContentDescription("Usar tema claro").assertExists()

        compose.onNodeWithText("Maior preço").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("nav-lists").performClick()
        compose.waitForIdle()
        val cafeTop = compose.onNodeWithText("Café em grãos").fetchSemanticsNode().boundsInRoot.top
        val bananaTop = compose.onNodeWithText("Banana prata").fetchSemanticsNode().boundsInRoot.top
        assertTrue("maior preço deve colocar Café antes de Banana", cafeTop < bananaTop)
    }

    @Test
    fun perfilAbrePreferenciasLocaisReais() {
        var remote by mutableStateOf(seed())
        var dark by mutableStateOf(false)
        compose.setContent {
            EsqueceuTheme(darkTheme = dark) {
                SyncedShoppingApp(
                    data = remote,
                    onChange = { _, next -> remote = next; true },
                    onThemeToggle = { dark = !dark },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Perfil").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Preferências locais").assertExists()
        compose.onNodeWithText("Tema escuro").assertExists()
        compose.onNodeWithContentDescription("Usar tema escuro").performClick()
        compose.waitForIdle()
        assertTrue("tema local deve alternar", dark)
        compose.onNodeWithText("Nome (A–Z)").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Fechar").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("nav-settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Nome (A–Z)").assertIsSelected()
    }

    @Test
    fun perfilTambemFuncionaComThemeToggleExterno() {
        var remote by mutableStateOf(seed())
        var dark by mutableStateOf(false)
        compose.setContent {
            EsqueceuTheme(darkTheme = dark) {
                SyncedShoppingApp(
                    data = remote,
                    onChange = { _, next -> remote = next; true },
                    themeControls = {
                        ThemeToggle(darkTheme = dark, onToggle = { dark = !dark })
                    },
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Perfil").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Usar tema escuro").performClick()
        compose.waitForIdle()
        assertTrue("ThemeToggle externo deve continuar funcionando", dark)
    }

    @Test
    fun ilustracoesAutomaticasEAjustesRespeitamIconeManual() {
        var remote by mutableStateOf(ShoppingData(
            lists = listOf(
                ShoppingList(id = "mercado", name = "Mercado", iconId = "banana"),
                ShoppingList(id = "casa", name = "Casa", iconId = "cafe"),
                ShoppingList(id = "auto-casa", name = "Casa", iconId = null),
            ),
            items = emptyList(),
        ))
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNode(
            hasContentDescription("Ilustração de Mercado") and hasAnyAncestor(hasTestTag("collection-mercado")),
            useUnmergedTree = true,
        ).assertExists()
        compose.onNode(
            hasContentDescription("Ilustração de sacola de compras") and hasAnyAncestor(hasTestTag("collection-mercado")),
            useUnmergedTree = true,
        ).assertDoesNotExist()

        compose.onNodeWithTag("lists-carousel").performScrollToIndex(2)
        compose.waitForIdle()
        compose.onNode(
            hasContentDescription("Ilustração de Casa") and hasAnyAncestor(hasTestTag("collection-casa")),
            useUnmergedTree = true,
        ).assertExists()
        compose.onNode(
            hasContentDescription("Ilustração de luminária") and hasAnyAncestor(hasTestTag("collection-casa")),
            useUnmergedTree = true,
        ).assertDoesNotExist()

        compose.onNodeWithTag("lists-carousel").performScrollToIndex(3)
        compose.waitForIdle()
        compose.onNode(
            hasContentDescription("Ilustração de luminária") and hasAnyAncestor(hasTestTag("collection-auto-casa")),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun trocaIconePorAcaoSemanticaEPorToqueLongo() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Trocar ícone de Mercado").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Escolher ícone").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("collection-mercado").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Escolher ícone").assertExists()
    }

    @Test
    fun criarListaComIconeManualPeloSeletorPesquisavel() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        openNewList()
        compose.onNode(hasSetTextAction() and hasAnyDescendant(hasText("Nome da lista")), useUnmergedTree = true)
            .performTextInput("Farmácia")
        compose.onNodeWithContentDescription("Escolher ícone").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Twemoji", substring = true).assertExists()
        compose.onNodeWithText("CC-BY 4.0", substring = true).assertExists()
        compose.onNodeWithTag("icon-search").performTextInput("dipirona")
        compose.waitForIdle()
        compose.onNodeWithTag("icon-option-remedio").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Criar lista").performClick()
        compose.waitForIdle()

        val created = remote.lists.first { it.name == "Farmácia" }
        assertEquals("remedio", created.iconId)
        compose.onNodeWithTag("collection-${created.id}").assertIsSelected().assertIsDisplayed()
        compose.onNodeWithTag("nav-settings").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("nav-lists").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("collection-${created.id}").assertIsSelected().assertIsDisplayed()
    }

    @Test
    fun criarListaNoAutomaticoSalvaIconIdNulo() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        openNewList()
        compose.onNode(hasSetTextAction() and hasAnyDescendant(hasText("Nome da lista")), useUnmergedTree = true)
            .performTextInput("Mercado novo")
        compose.onNodeWithContentDescription("Escolher ícone").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("icon-auto").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Criar lista").performClick()
        compose.waitForIdle()

        assertNull(remote.lists.first { it.name == "Mercado novo" }.iconId)
    }

    @Test
    fun editorDeItemSelecionaIconeManualEAutomatico() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Adicionar ao mercado").performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasAnyDescendant(hasText("Nome do item")), useUnmergedTree = true)
            .performTextInput("Café em grãos")
        compose.onNodeWithContentDescription("Escolher ícone").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("icon-search").performTextInput("café em grãos")
        compose.waitForIdle()
        compose.onNodeWithTag("icon-option-cafe").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Colocar na lista").performScrollTo().performClick()
        compose.waitForIdle()

        val added = remote.items.first { it.name == "Café em grãos" }
        assertEquals("cafe", added.iconId)

        compose.onNodeWithText("Café em grãos").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Escolher ícone").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("icon-auto").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Salvar alterações").performScrollTo().performClick()
        compose.waitForIdle()
        assertNull(remote.items.first { it.id == added.id }.iconId)
    }

    @Test
    fun trocarIconeDeListaExistentePeloMenuEDepoisPorToqueLongo() {
        var remote by mutableStateOf(seed())
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = remote, onChange = { _, next -> remote = next; true })
            }
        }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Trocar ícone de Mercado").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("icon-search").performTextInput("banana prata")
        compose.waitForIdle()
        compose.onNodeWithTag("icon-option-banana").performClick()
        compose.waitForIdle()
        assertEquals("banana", remote.lists.first { it.id == "mercado" }.iconId)
        compose.onNodeWithTag("collection-mercado").assertExists()

        compose.onNodeWithTag("collection-mercado").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Escolher ícone").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Escolher ícone").assertDoesNotExist()
    }
}
