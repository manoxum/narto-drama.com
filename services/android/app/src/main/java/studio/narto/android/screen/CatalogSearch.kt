package studio.narto.android.screen

import studio.narto.android.browse.CatalogFilters
import studio.narto.android.browse.CatalogFacets
import android.os.Handler
import android.os.Looper
import studio.narto.android.source.CatalogDiscovery
import studio.narto.android.source.CatalogSnapshot
import studio.narto.android.source.LatestRequest
import studio.narto.android.storage.HistoryStore
import studio.narto.android.storage.LocalDatabase
import studio.narto.android.offline.OfflineStore

/** Local ranking and remote discovery have independent, replaceable work queues. */
class CatalogSearch(private val local: LocalDatabase, private val history: HistoryStore,
    private val source: CatalogDiscovery, private val offline: OfflineStore? = null) : AutoCloseable {
    private val main = Handler(Looper.getMainLooper())
    private val ranking = LatestRequest({ main.post(it) })
    private val discovery = LatestRequest({ main.post(it) }, source::cancelSearch)
    var filters = CatalogFilters()
    var facets = CatalogFacets()
        private set
    var catalogSize = 0
        private set
    private var currentCount = 24
    private var refreshHome: (() -> Unit)? = null
    private val homeTick = object : Runnable {
        override fun run() { refreshHome?.invoke() }
    }

    fun query(screen: CatalogScreen, view: String, query: String, count: Int) {
        cancel()
        currentCount = count
        screen.loading()
        main.postDelayed({ refresh(screen, view, query, currentCount) }, 180)
        if (view in listOf("discover", "explore") && query.trim().length >= 3) main.postDelayed({
            discovery.submit({ source.search(query) }) { result ->
                val message = result.fold({ partial ->
                    if (partial) "Resultados locais; fonte parcialmente indisponível." else ""
                }, { "Sem ligação à fonte. Resultados locais." })
                refresh(screen, view, query, currentCount, message)
            }
        }, 550)
    }
    fun refresh(screen: CatalogScreen, view: String, query: String, count: Int, message: String = "") {
        currentCount = count
        val isHome = view == "discover" && query.isBlank() && count == 24
        val selected = if (isHome) CatalogFilters() else filters
        main.removeCallbacks(homeTick)
        refreshHome = if (isHome) ({ refresh(screen, view, query, count) }) else null
        if (refreshHome != null) main.postDelayed(homeTick, 30000)
        ranking.submit({ CatalogSnapshot.read(local, history, view, query, count, selected, offline?.entries().orEmpty()) }) { result ->
            result.fold({ snapshot ->
                catalogSize = snapshot.cached; facets = snapshot.facets
                screen.filters(selected, snapshot.facets)
                screen.display(snapshot.items, message,
                    snapshot.canLoad, snapshot.resume, query, snapshot.total, snapshot.home)
            }, { screen.status("Não foi possível carregar. Tenta novamente.") })
        }
    }
    fun cancel() {
        refreshHome = null; main.removeCallbacksAndMessages(null); ranking.cancel(); discovery.cancel()
    }
    override fun close() { cancel(); ranking.close(); discovery.close() }
}
