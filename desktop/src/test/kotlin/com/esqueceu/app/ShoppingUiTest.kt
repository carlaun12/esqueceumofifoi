package com.esqueceu.app

import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ShoppingUiTest {

    @get:Rule
    val compose = createComposeRule()

    private fun initial() = ShoppingData(
        lists = listOf(ShoppingList(id = "mercado", name = "Mercado")),
        items = emptyList()
    )

    @Test
    fun adicionarItemSalvaEExibeNaListaNoTemaEscuro() {
        var lastSaved: ShoppingData? = null

        compose.setContent {
            EsqueceuTheme(darkTheme = true) {
                ShoppingApp(
                    initial = initial(),
                    persist = {
                        lastSaved = it
                        true
                    }
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Minhas listas").assertExists()
        compose.onNodeWithText("Buscar no mercado").assertExists()
        compose.onNodeWithText("Pendentes 0").assertExists()
        compose.onNodeWithText("Adicionar ao mercado").performClick()
        compose.waitForIdle()

        compose
            .onNode(hasSetTextAction() and hasAnyDescendant(hasText("Nome do item")), useUnmergedTree = true)
            .performTextInput("Arroz")

        compose.onNodeWithText("Colocar na lista").performScrollTo().performClick()
        compose.waitForIdle()

        val saved = lastSaved
        assertNotNull("persist deveria ter sido chamado", saved)
        assertTrue("item salvo deveria existir", saved!!.items.any { it.name == "Arroz" })

        compose.onNodeWithText("Arroz").assertExists()
        compose.onNodeWithText("Pendentes 1").assertExists()
    }
}
