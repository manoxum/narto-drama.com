package studio.narto.android.offline

import android.app.AlertDialog
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import studio.narto.android.R
import studio.narto.android.screen.Controls
import studio.narto.android.screen.NavigationBar
import studio.narto.android.screen.Theme
import studio.narto.android.storage.LocalDatabase

@androidx.media3.common.util.UnstableApi
class DownloadsScreen(private val context: Context, private val local: LocalDatabase, close: () -> Unit, private val open: (Download) -> Unit,
    private val navigate: (String) -> Unit = { close() }, private val store: OfflineStore = OfflineStore(context),
    private val erase: (Download, () -> Unit) -> Unit = { entry, done -> Downloads.remove(context, entry, done) },
    private val cleanup: () -> Unit = { Downloads.cleanup(context.applicationContext) }) {
    val root = Theme.column(context).apply { setBackgroundColor(Theme.background) }
    private val content = Theme.column(context)
    private val summary = Theme.text(context, "Disponíveis neste dispositivo", 12f, Theme.muted)
    private val filters = Theme.row(context)
    private val cards = mutableMapOf<String, DownloadCard>()
    private var items = emptyList<DownloadItem>()
    private var filter = "Todos"
    private var signature = ""
    private var library: DownloadLibrary? = null
    private var confirmation: AlertDialog? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() { library?.refresh(); handler.postDelayed(this, 60000) }
    }
    init {
        root.addView(Theme.row(context).apply {
            addView(Controls.icon(context, R.drawable.ic_back, "Voltar", action = close))
            addView(Theme.column(context).apply {
                setPadding(Theme.dp(context, 12), 0, 0, 0)
                addView(Theme.text(context, "Downloads", 22f).apply { typeface = Theme.weight(Theme.body(context), 700) })
                addView(summary)
            }, LinearLayout.LayoutParams(0, -2, 1f))
        })
        root.addView(Theme.space(context, 16))
        listOf("Todos", "Guardados", "Temporários").forEach { name ->
            filters.addView(Theme.button(context, name) {
                filter = name; signature = ""; styleFilters(); render()
            }.apply {
                textSize = 12f; minHeight = Theme.dp(context, 48); contentDescription = "Mostrar $name"
            }, LinearLayout.LayoutParams(-2, Theme.dp(context, 48)).apply { rightMargin = Theme.dp(context, 6) })
        }
        root.addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(filters) })
        root.addView(Theme.space(context, 12))
        root.addView(Theme.scroll(context, content), LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(Theme.space(context, 12))
        root.addView(NavigationBar(context, "downloads", navigate).root)
        content.addView(ProgressBar(context).apply { contentDescription = "A ler os downloads" }, LinearLayout.LayoutParams(Theme.dp(context, 28), Theme.dp(context, 28)))
        styleFilters()
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                library = DownloadLibrary(local, store) { loaded, failed ->
                    if (failed) error() else { items = loaded.orEmpty(); render() }
                }
                library?.refresh(); handler.postDelayed(ticker, 60000)
                cleanup()
            }
            override fun onViewDetachedFromWindow(view: View) {
                library?.close(); library = null; handler.removeCallbacksAndMessages(null)
                confirmation?.dismiss(); confirmation = null
            }
        })
    }
    private fun styleFilters() {
        for (i in 0 until filters.childCount) (filters.getChildAt(i) as Button).apply {
            isSelected = text.toString() == filter
            background = Controls.surface(context, selected = isSelected)
            setTextColor(if (isSelected) Theme.accent else Theme.muted)
        }
    }
    private fun render() {
        val visible = items.filter { filter == "Todos" || (filter == "Guardados") == it.entry.pinned }
        val ready = visible.count { it.entry.state == "ready" }
        val bytes = visible.sumOf { it.entry.bytes }
        summary.text = if (items.isEmpty()) "Para assistir sem ligação" else "$ready ${if (ready == 1) "disponível" else "disponíveis"} · " + downloadSize(bytes)
        val nextSignature = filter + visible.joinToString { "${it.key}:${it.title}" }
        if (nextSignature == signature && cards.isNotEmpty()) {
            visible.forEach { cards[it.key]?.update(it.entry) }; return
        }
        signature = nextSignature; content.removeAllViews(); cards.clear()
        if (visible.isEmpty()) { empty(); return }
        visible.groupBy { it.entry.slug }.values.forEach { group ->
            content.addView(Theme.text(context, group.first().title, 16f).apply { typeface = Theme.weight(Theme.body(context), 600); maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            content.addView(Theme.space(context, 8))
            group.forEach { item ->
                val card = DownloadCard(context, item, { selected ->
                    val current = store.find(selected.slug, selected.episode.number)
                    if (current?.state == "ready" && !DownloadPolicy.expired(current.pinned, current.watchedAt, System.currentTimeMillis())) open(current)
                    else library?.refresh()
                }, ::remove)
                cards[item.key] = card
                content.addView(card.root); content.addView(Theme.space(context, 8))
            }
            content.addView(Theme.space(context, 12))
        }
    }
    private fun empty() {
        content.addView(Theme.column(context, 20).apply {
            background = Theme.rounded(Theme.panel, Theme.dp(context, 8).toFloat())
            addView(ImageView(context).apply { setImageResource(R.drawable.ic_download); setColorFilter(Theme.muted) }, LinearLayout.LayoutParams(Theme.dp(context, 32), Theme.dp(context, 32)))
            addView(Theme.space(context, 16))
            addView(Theme.text(context, if (items.isEmpty()) "Ainda sem downloads" else "Sem ${filter.lowercase()}", 18f).apply { typeface = Theme.weight(Theme.body(context), 600) })
            addView(Theme.text(context, if (items.isEmpty()) "Guarda episódios no leitor para assistir sem ligação." else "Não há episódios nesta categoria.", 13f, Theme.muted))
            addView(Theme.space(context, 16))
            addView(Controls.action(context, R.drawable.ic_discover, if (items.isEmpty()) "Explorar séries" else "Ver todos", true) {
                if (items.isEmpty()) navigate("discover") else { filter = "Todos"; signature = ""; styleFilters(); render() }
            })
        })
    }
    private fun remove(entry: Download) {
        confirmation?.dismiss()
        confirmation = AlertDialog.Builder(context).setTitle("Remover este download?")
            .setMessage("Episódio ${entry.episode.number}. Para assistir offline novamente, será necessário descarregá-lo outra vez.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Remover") { _, _ ->
                erase(entry) { library?.refresh() }
            }.show()
    }
    private fun error() {
        signature = ""; cards.clear(); content.removeAllViews()
        content.addView(Theme.text(context, "Não foi possível abrir os downloads.", 14f, Theme.muted))
        content.addView(Theme.button(context, "Tentar novamente") { library?.refresh() })
    }
}
