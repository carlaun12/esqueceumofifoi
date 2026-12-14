package com.esqueceu.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ShoppingUiTest {

    @get:Rule
    val compose = createComposeRule()

    private fun initial() = ShoppingData(
        lists = emptyList(),
        items = emptyList()
    )

    @Test
    fun adicionarItemSemTagsSalvaEExibeNoTemaEscuro() {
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

        compose.onNodeWithText("Adicionar item").performClick()
        compose.waitForIdle()

        compose
            .onNode(hasSetTextAction() and hasAnyDescendant(hasText("Nome do item")), useUnmergedTree = true)
            .performTextInput("Arroz")

        compose.onNodeWithText("Salvar item").performScrollTo().performClick()
        compose.waitForIdle()

        val saved = lastSaved
        assertNotNull("persist deveria ter sido chamado", saved)
        assertTrue("item salvo deveria existir", saved!!.items.any { it.name == "Arroz" })
        assertTrue(saved.items.single().tagIds.isEmpty())

        compose.onNodeWithText("Arroz").assertExists()
    }

    @Test
    fun criarTagNoEditorPreservaRascunhoESelecionaTag() {
        var lastSaved = initial()
        compose.setContent {
            EsqueceuTheme {
                ShoppingApp(initial(), persist = { lastSaved = it; true })
            }
        }

        compose.onNodeWithText("Adicionar item").performClick()
        compose
            .onNode(hasSetTextAction() and hasAnyDescendant(hasText("Nome do item")), useUnmergedTree = true)
            .performTextInput("Arroz")
        compose.onNodeWithContentDescription("Adicionar tag").performClick()
        compose
            .onNode(hasSetTextAction() and hasAnyDescendant(hasText("Nome da tag")), useUnmergedTree = true)
            .performTextInput("Feira")
        compose.onNodeWithText("Criar tag").performClick()
        compose.onNodeWithText("Salvar item").performScrollTo().performClick()
        compose.waitForIdle()

        val tag = lastSaved.lists.single()
        val item = lastSaved.items.single()
        assertEquals("Feira", tag.name)
        assertEquals("Arroz", item.name)
        assertEquals(setOf(tag.id), item.tagIds)
    }

    @Test
    fun toqueLongoMostraExcluirESalvaSemApagarItem() {
        val tag = ShoppingList("feira", "Feira")
        val item = ShoppingItem(name = "Arroz", tagIds = setOf(tag.id))
        val initial = ShoppingData(listOf(tag), listOf(item))
        var lastSaved = initial
        compose.setContent {
            EsqueceuTheme {
                ShoppingApp(initial, persist = { lastSaved = it; true })
            }
        }

        compose.onNode(hasText("Feira") and hasText("Arroz").not() and hasClickAction())
            .performSemanticsAction(SemanticsActions.OnLongClick) { it() }
        compose.onNodeWithText("Excluir").assertExists()
        assertEquals(initial, lastSaved)
        compose.onNodeWithContentDescription("Excluir Feira").performClick()
        compose.waitForIdle()

        assertTrue(lastSaved.lists.isEmpty())
        assertEquals(listOf(item.copy(tagIds = emptySet())), lastSaved.items)
        compose.onNodeWithText("Arroz").assertExists()
    }
}
