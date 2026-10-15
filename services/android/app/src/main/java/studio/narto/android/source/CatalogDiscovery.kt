package studio.narto.android.source

/** Remote discovery is optional; local search remains available while it waits or fails. */
interface CatalogDiscovery {
    fun search(query: String): Boolean
    fun cancelSearch()
}
