package studio.narto.android.browse

/** The home shelves and the full catalog are distinct destinations. */
class CatalogNavigation {
    var view = "discover"
    var query = ""
    var count = 24
    val home: Boolean get() = view == "discover" && query.isBlank() && count == 24

    fun go(destination: String) { view = destination; query = ""; count = 24 }
    fun more() {
        if (home) go("explore") else count += 24
    }
    fun back(): Boolean {
        if (home) return false
        go("discover")
        return true
    }
    fun restore(destination: String, search: String, limit: Int) {
        view = if (destination == "discover" && search.isBlank() && limit > 24) "explore" else destination
        query = search; count = limit
    }
}
