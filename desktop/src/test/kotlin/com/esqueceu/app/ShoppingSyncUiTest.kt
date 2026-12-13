package com.esqueceu.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
            ShoppingItem(id = "i1", tagIds = setOf("mercado"), name = "Arroz", quantity = BigDecimal.ONE,
                unit = "un", priceCents = 500, note = "", link = "", purchased = false),
            ShoppingItem(id = "i2", tagIds = setOf("viagem"), name = "Mochila", quantity = BigDecimal.ONE,
                unit = "un", priceCents = null, note = "", link = "", purchased = false)
        )
    )

    private fun searchField() = compose.onNode(hasSetTextAction(), useUnmergedTree = true)

    @Test
    fun itemComDuasTagsApareceNosDoisFiltrosComOMesmoEstado() {
        var data by mutableStateOf(seed().let { seed ->
            seed.copy(items = seed.items.map { item ->
                if (item.id == "i1") item.copy(tagIds = setOf("mercado", "viagem")) else item
            })
        })
        compose.setContent {
            EsqueceuTheme {
                SyncedShoppingApp(data = data, onChange = { _, next -> data = next; true })
            }
        }

        compose.onNode(hasText("Mercado") and hasClickAction()).performClick()
        compose.onNodeWithText("Arroz").assertExists()
        compose.onNodeWithText("Mochila").assertDoesNotExist()
        compose.onNodeWithContentDescription("Marcar Arroz como comprado").performClick()

        compose.onNode(hasText("Viagem") and hasText("Mochila").not() and hasClickAction()).performClick()
        compose.onNodeWithText("Arroz").assertDoesNotExist()
        compose.onNodeWithText("Comprados · 1").performClick()
        compose.onNodeWithText("Arroz").assertExists()

        compose.onNode(hasText("Tudo") and hasClickAction()).performClick()
        compose.onNodeWithText("Comprados · 1").assertExists()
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

        compose.onNode(hasText("Viagem") and hasText("Mochila").not() and hasClickAction()).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Mochila").assertExists()

        remote = remote.copy(
            lists = remote.lists.filterNot { it.id == "viagem" },
            items = remote.items.filterNot { "viagem" in it.tagIds }
        )
        compose.waitForIdle()

        compose.onNodeWithText("Suas compras").assertExists()
        compose.onNodeWithText("Tudo").assertExists()
        assertTrue("lista removida nao deve permanecer selecionada", remote.lists.none { it.id == "viagem" })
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
}
