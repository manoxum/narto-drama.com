package studio.narto.android.browse

import org.junit.Assert.*
import org.junit.Test

class CatalogNavigationTest {
    @Test fun exploringAndPagingReturnHomeInsteadOfClosingTheApp() {
        val navigation = CatalogNavigation()
        assertFalse(navigation.back())
        navigation.more()
        assertEquals("explore", navigation.view)
        assertEquals(24, navigation.count)
        navigation.more()
        assertEquals(48, navigation.count)
        assertTrue(navigation.back())
        assertTrue(navigation.home)
        assertFalse(navigation.back())
    }
    @Test fun searchTabsAndLegacyRestoredExplorationHaveAHomeDestination() {
        val navigation = CatalogNavigation()
        listOf("list", "history", "downloads").forEach {
            navigation.go(it); assertTrue(navigation.back()); assertTrue(navigation.home)
        }
        navigation.query = "riqueza"
        assertTrue(navigation.back()); assertEquals("", navigation.query)
        navigation.restore("discover", "", 72)
        assertEquals("explore", navigation.view)
        assertTrue(navigation.back()); assertEquals(24, navigation.count)
    }
}
