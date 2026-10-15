package studio.narto.android.screen

import studio.narto.android.browse.CatalogFilters
import studio.narto.android.browse.CatalogFacets
import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.widget.*
import android.view.View
import android.content.res.ColorStateList
import studio.narto.android.R
import studio.narto.android.model.Series
import studio.narto.android.home.HomeItem
import studio.narto.android.home.HomeShelf
import studio.narto.android.home.HomeShelves

class CatalogScreen(private val context: Context, images: Images, query: String, private val view: String,
    onQuery: (String) -> Unit, onView: (String) -> Unit, onPair: () -> Unit,
    open: (Series) -> Unit, more: () -> Unit, onFilters: () -> Unit = {}, openHome: (HomeItem) -> Unit = { open(it.series) }) {
    val root = Theme.column(context).apply { setBackgroundColor(Theme.background) }
    private var metricWarning = false
    private var filtered = false
    private val content = Theme.column(context)
    private val cards = Theme.column(context)
    private val status = Theme.text(context, "", 12f, Theme.muted).apply { visibility = View.GONE }
    private val heading = Theme.text(context, "Explorar", 20f).apply { typeface = Theme.weight(Theme.body(context), 600) }
    private val count = Theme.text(context, "", 12f, Theme.muted)
    private val progress = ProgressBar(context).apply {
        indeterminateTintList = ColorStateList.valueOf(Theme.accent); visibility = View.GONE
        contentDescription = "A pesquisar"
    }
    private val filter = Controls.icon(context, R.drawable.ic_filter, "Filtros e ordenação", action = onFilters)
    private val tiles = SeriesTiles(context, images, open)
    private val shelves = HomeShelves(context, images, openHome)
    private lateinit var searchArea: LinearLayout
    private lateinit var searchInput: EditText
    private var previousHome: List<HomeShelf>? = null
    private val footer = Controls.icon(context, R.drawable.ic_more, "Carregar mais séries", action = more)
    init {
        val header = Theme.row(context)
        if (view != "discover") header.addView(Controls.icon(context, R.drawable.ic_back, "Voltar ao início") { onView("discover") }.apply { background = Controls.flatSurface(context) })
        else header.addView(ImageView(context).apply { setImageResource(R.drawable.narto_symbol); contentDescription = "Narto Studio" }, LinearLayout.LayoutParams(Theme.dp(context, 38), Theme.dp(context, 38)))
        header.addView(Space(context), LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(Controls.icon(context, R.drawable.ic_search, "Abrir pesquisa") {
            searchArea.visibility = View.VISIBLE; searchInput.requestFocus()
            (context.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showSoftInput(searchInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }.apply { background = Controls.flatSurface(context) })
        header.addView(Controls.icon(context, R.drawable.ic_qr, "Emparelhar com a web", action = onPair).apply { background = Controls.flatSurface(context) })
        root.addView(header); root.addView(Theme.space(context, 16))
        val search = Theme.row(context).apply { background = Theme.rounded(Theme.panel, Theme.dp(context, 16).toFloat(), true); setPadding(Theme.dp(context, 14), 0, Theme.dp(context, 10), 0) }
        search.addView(ImageView(context).apply { setImageResource(R.drawable.ic_search); setColorFilter(Theme.muted) }, LinearLayout.LayoutParams(Theme.dp(context, 19), Theme.dp(context, 19)))
        val input = EditText(context).apply {
            hint = "Pesquisar"; setSingleLine(true); setTextColor(android.graphics.Color.WHITE)
            setHintTextColor(Theme.muted); textSize = 14f; typeface = Theme.body(context)
            background = null; setPadding(Theme.dp(context, 10), 0, 0, 0); setText(query)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            contentDescription = "Pesquisar séries"
        }
        searchArea = search; searchInput = input
        search.visibility = if (query.isBlank()) View.GONE else View.VISIBLE
        search.addView(input, LinearLayout.LayoutParams(0, Theme.dp(context, 52), 1f)); search.addView(filter, LinearLayout.LayoutParams(Theme.dp(context, 48), Theme.dp(context, 48))); root.addView(search)
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { onQuery(s.toString()) }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        val section = Theme.row(context)
        section.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        section.addView(count)
        section.addView(progress, LinearLayout.LayoutParams(Theme.dp(context, 20), Theme.dp(context, 20)).apply { leftMargin = Theme.dp(context, 10) })
        content.addView(Theme.space(context, 16)); content.addView(section); content.addView(status)
        content.addView(Theme.space(context, 12)); content.addView(cards)
        root.addView(Theme.scroll(context, content), LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(NavigationBar(context, view, onView).root)
    }
    fun filters(value: CatalogFilters, facets: CatalogFacets) {
        filtered = value.count > 0
        if (value.count > 0 || value.sort.isNotEmpty()) searchArea.visibility = View.VISIBLE
        filter.contentDescription = "Filtros e ordenação${if (value.count > 0) ": ${value.count} ativos" else ""}"
        filter.tooltipText = filter.contentDescription
        filter.setColorFilter(if (value.count > 0 || value.sort.isNotEmpty()) Theme.accent else Theme.muted)
        metricWarning = (value.sort == "views" && !facets.views) || (value.sort == "popular" && !facets.popularity)
    }
    fun loading() { status(""); progress.visibility = View.VISIBLE }
    fun status(message: String) {
        progress.visibility = View.GONE
        status.text = message; status.visibility = if (message.isBlank()) View.GONE else View.VISIBLE
    }
    fun display(items: List<Series>, message: String, canLoad: Boolean, resume: Map<String, String> = emptyMap(), query: String = "", total: Int? = null, home: List<HomeShelf>? = null) {
        status(message.ifBlank { if (metricWarning) "A fonte ainda não publicou estas métricas." else "" })
        heading.text = when { query.isNotBlank() -> "Resultados"; view == "list" -> "Minha lista"; view == "history" -> "Histórico"; else -> "Explorar" }
        count.text = total?.toString().orEmpty()
        heading.visibility = if (home != null) View.GONE else View.VISIBLE
        count.visibility = heading.visibility
        if (query.isNotBlank()) searchArea.visibility = View.VISIBLE
        if (home != null && previousHome == home) return
        previousHome = home; cards.removeAllViews()
        footer.contentDescription = if (home != null) "Explorar catálogo" else "Carregar mais séries"
        footer.tooltipText = footer.contentDescription
        if (items.isEmpty()) cards.addView(Theme.text(context, if (query.isNotBlank() || filtered) "Sem resultados" else "Ainda sem séries", 14f, Theme.muted))
        if (home != null) shelves.add(cards, home) else tiles.add(cards, items, resume)
        if (canLoad) cards.addView(footer, LinearLayout.LayoutParams(-1, Theme.dp(context, 48)))
        cards.addView(Theme.space(context, 18))
    }
}
