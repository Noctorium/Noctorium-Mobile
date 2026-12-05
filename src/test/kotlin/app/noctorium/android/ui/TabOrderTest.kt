package app.noctorium.android.ui

import app.noctorium.core.Destination
import kotlin.test.Test
import kotlin.test.assertEquals

/** The tabs in the listener's order: names not known are forgotten, and Settings stays last. */
class TabOrderTest {

    @Test
    fun `the listener's tabs come first, unknown names are dropped, and Settings stays at the end`() {
        val ordered = orderedTabs(listOf("QUEUE", "NOW_PLAYING", "SETTINGS", "LIBRARY"))
        assertEquals(listOf(Destination.QUEUE, Destination.LIBRARY, Destination.HOME), ordered.take(3))
        assertEquals(Destination.SETTINGS, ordered.last())
        assertEquals(PHONE_TAB_ORDER.toSet(), ordered.toSet())
    }

    @Test
    fun `a tab moves one place, and no further than the ends`() {
        val usual = orderedTabs(emptyList())
        assertEquals(PHONE_TAB_ORDER, usual)
        assertEquals(listOf("SEARCH", "HOME"), movedTab(usual, Destination.SEARCH, -1).take(2))
        assertEquals(usual.map { it.name }, movedTab(usual, Destination.HOME, -1))
        assertEquals(listOf(Destination.SEARCH, Destination.HOME), visibleTabs(emptySet(), order = listOf("SEARCH")).take(2))
    }
}
