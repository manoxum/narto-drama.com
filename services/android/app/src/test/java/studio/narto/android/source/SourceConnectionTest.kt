package studio.narto.android.source

import java.net.URLEncoder
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Public-source contract through the Android transport; never records HTML or media URLs. */
class SourceConnectionTest {
    @Test fun liveCatalogAndLongSearchReachTheSource() {
        assumeTrue("LIVE_SOURCE=1 required", System.getenv("LIVE_SOURCE") == "1")
        val http = SourceHttp(timeoutSeconds = 12, maxAttempts = 1)
        try {
            val page = CatalogParser.page(http.get("${Policy.BASE}/?lang=pt-PT"))
            assertTrue("public catalog must contain titles", page.items.isNotEmpty())
            assertTrue("pagination must remain on the approved source", page.next == null || Policy.source(page.next))
            val query = "sono de 300 anos meus pets mandam em tudo"
            val search = CatalogParser.search(http.get("${Policy.BASE}/search?q=${URLEncoder.encode(query, "UTF-8")}&limit=50&lang=pt-PT", true))
            assertTrue("public search must discover the reported title", search.items.any {
                it.slug == "sono-de-300-anos-meus-pets-mandam-em-tudo"
            })
            assertEquals("reported title must remain first after Android ranking",
                "sono-de-300-anos-meus-pets-mandam-em-tudo", Ranking.rank(query, search.items).first().slug)
        } finally { http.close() }
    }
}
