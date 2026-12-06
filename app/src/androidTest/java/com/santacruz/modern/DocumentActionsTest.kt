package com.santacruz.modern

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.santacruz.modern.ui.DocumentActions
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DocumentActionsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun bothDocumentSurfacesUseTheSameAccessibleSingleRowAtLargeText() {
        val clicks = mutableListOf<String>()
        compose.setContent { SpanishTestTheme {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                Column(Modifier.width(320.dp).padding(16.dp)) {
                    listOf("receipt", "statement").forEach { prefix ->
                        DocumentActions(prefix, true, { clicks += "$prefix-share" }, { clicks += "$prefix-print" },
                            { clicks += "$prefix-save" }, { clicks += "$prefix-open" })
                    }
                }
            }
        } }
        val labels = listOf("Compartir", "Imprimir", "Descargar", "Abrir")
        listOf("receipt", "statement").forEach { prefix ->
            val nodes = listOf("share", "print", "save", "open").mapIndexed { index, action ->
                val node = compose.onNodeWithTag("$prefix-$action")
                node.assertContentDescriptionEquals(labels[index]).assertHasClickAction().assertIsEnabled()
                compose.onAllNodes(hasText(labels[index])).assertCountEquals(0)
                node.performClick()
                node.fetchSemanticsNode()
            }
            val dp = compose.density.density
            nodes.forEach { assertTrue(it.boundsInRoot.width / dp >= 48f); assertTrue(it.boundsInRoot.height / dp >= 48f) }
            nodes.zipWithNext().forEach { (left, right) ->
                assertEquals(left.boundsInRoot.top, right.boundsInRoot.top, 1f)
                assertTrue(right.boundsInRoot.left - left.boundsInRoot.right >= 7.9f * dp)
            }
        }
        assertEquals(listOf("receipt-share","receipt-print","receipt-save","receipt-open",
            "statement-share","statement-print","statement-save","statement-open"), clicks)
    }
    @Test fun disabledDocumentsCannotDispatchAnyAction() {
        var calls = 0
        compose.setContent { SpanishTestTheme {
            DocumentActions("receipt", false, { calls++ }, { calls++ }, { calls++ }, { calls++ })
        } }
        listOf("share", "print", "save", "open").forEach { compose.onNodeWithTag("receipt-$it").assertIsNotEnabled() }
        assertEquals(0, calls)
    }
}
