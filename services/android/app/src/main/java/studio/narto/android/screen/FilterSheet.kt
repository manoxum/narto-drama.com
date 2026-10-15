package studio.narto.android.screen

import android.app.AlertDialog
import android.content.Context
import android.view.Gravity
import android.widget.*
import studio.narto.android.R
import studio.narto.android.browse.CatalogFacets
import studio.narto.android.browse.CatalogFilters

/** Compact, explicit filter controls; committing once avoids repeated source work. */
class FilterSheet(private val context: Context, value: CatalogFilters, private val facets: CatalogFacets,
    private val apply: (CatalogFilters) -> Unit) {
    private var draft = value
    fun show(): AlertDialog {
        val body = Theme.column(context, 20)
        val dialog = AlertDialog.Builder(context).setView(body).create()
        val header = Theme.row(context)
        header.addView(Theme.text(context, "Filtros", 23f), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(Controls.icon(context, R.drawable.ic_back, "Fechar filtros", action = dialog::dismiss))
        body.addView(header)
        val fields = Theme.column(context)
        val genres = Controls.action(context, R.drawable.ic_discover, genreLabel(), action = {})
        genres.setOnClickListener {
            GenrePicker(context, facets.genres, draft.genres) { chosen ->
                draft = draft.copy(genres = chosen)
                (genres.getChildAt(1) as TextView).text = genreLabel(); genres.contentDescription = genreLabel()
            }.show()
        }
        fields.addView(Theme.text(context, "Géneros", 12f, Theme.muted)); fields.addView(genres)
        selector(fields, "Dublagem", CatalogFilters.audioOptions, draft.audio) { draft = draft.copy(audio = it) }
        val years = listOf("0" to "Qualquer ano") + (facets.years + listOfNotNull(draft.year.takeIf { it > 0 })).distinct().sortedDescending().map { it.toString() to it.toString() } + listOf("-1" to "Não informado")
        selector(fields, "Ano", years, draft.year.toString()) { draft = draft.copy(year = it.toInt()) }
        selector(fields, "Estado", CatalogFilters.statusOptions, draft.status) { draft = draft.copy(status = it) }
        selector(fields, "Ordenar", CatalogFilters.sortOptions, draft.sort) { draft = draft.copy(sort = it) }
        fields.addView(Theme.space(context, 12))
        fields.addView(Theme.text(context, "Dados não publicados ficam como não informados. Mais longos = mais episódios.", 12f, Theme.muted))
        if (!facets.views || !facets.popularity) fields.addView(Theme.text(context, "Métricas da fonte indisponíveis ficam no fim da ordenação.", 12f, Theme.muted))
        body.addView(Theme.scroll(context, fields), LinearLayout.LayoutParams(-1, 0, 1f))
        body.addView(Theme.space(context, 16))
        val actions = Theme.row(context)
        actions.addView(Controls.icon(context, R.drawable.ic_refresh, "Limpar filtros e ordenação") {
            dialog.dismiss(); FilterSheet(context, CatalogFilters(), facets, apply).show()
        }, LinearLayout.LayoutParams(Theme.dp(context, 48), Theme.dp(context, 48)))
        actions.addView(Controls.action(context, R.drawable.ic_check, "Aplicar", true) { apply(draft); dialog.dismiss() },
            LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = Theme.dp(context, 12) })
        body.addView(actions)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(Theme.rounded(Theme.background, Theme.dp(context, 24).toFloat(), true))
            setGravity(Gravity.BOTTOM)
            setLayout(-1, (context.resources.displayMetrics.heightPixels * 0.88f).toInt())
        }
        return dialog
    }
    private fun genreLabel() = if (draft.genres.isEmpty()) "Qualquer género" else "${draft.genres.size} selecionados"
    private fun selector(parent: LinearLayout, label: String, options: List<Pair<String, String>>, value: String, change: (String) -> Unit) {
        parent.addView(Theme.space(context, 14)); parent.addView(Theme.text(context, label, 12f, Theme.muted))
        val spinner = Spinner(context).apply {
            contentDescription = label
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, options.map { it.second })
            background = Theme.rounded(Theme.panel, Theme.dp(context, 12).toFloat(), true)
            setSelection(options.indexOfFirst { it.first == value }.coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: android.view.View?, position: Int, id: Long) {
                    (v as? TextView)?.apply { setTextColor(android.graphics.Color.WHITE); typeface = Theme.body(context); textSize = 14f }
                    change(options[position].first)
                }
                override fun onNothingSelected(p: AdapterView<*>?) = Unit
            }
        }
        parent.addView(spinner, LinearLayout.LayoutParams(-1, Theme.dp(context, 52)))
    }
}
