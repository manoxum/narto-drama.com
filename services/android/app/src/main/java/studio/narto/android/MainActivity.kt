package studio.narto.android

import studio.narto.android.pip.PictureInPictureActivity
import androidx.activity.OnBackPressedCallback
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import java.util.concurrent.Executors
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import studio.narto.android.model.*
import studio.narto.android.browse.CatalogFilters
import studio.narto.android.browse.CatalogNavigation
import studio.narto.android.source.*
import studio.narto.android.storage.*
import studio.narto.android.pairing.*
import studio.narto.android.screen.*
import studio.narto.android.playback.PlayerScreen
import studio.narto.android.playback.RecoveryBudget
import studio.narto.android.playback.FullscreenSession
import studio.narto.android.offline.OfflineStore
import studio.narto.android.offline.DownloadsScreen

@androidx.media3.common.util.UnstableApi
class MainActivity : PictureInPictureActivity() {
    private lateinit var local: LocalDatabase
    private lateinit var episodes: EpisodeStore
    private lateinit var history: HistoryStore
    private lateinit var source: CatalogRepository
    private lateinit var searches: CatalogSearch
    private val images = Images()
    private val jobs = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private val browse = CatalogNavigation()
    private var catalog: CatalogScreen? = null
    private var detail: Detail? = null
    private var player: PlayerScreen? = null
    override val picturePlayer get() = player
    private val presentation by lazy { FullscreenSession(this) }
    private var selectedSlug: String? = null
    private var restoreEpisode: Int? = null
    private var episodeNumber = 1
    private var restoredPlaying = true
    private val recovery = RecoveryBudget()
    private var stopped = false
    private var route = "catalog"
    private val scanner = registerForActivityResult(ScanContract()) { result -> result.contents?.let(::handleScan) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        local = LocalDatabase(this); episodes = EpisodeStore(local); history = HistoryStore(local, episodes)
        source = CatalogRepository(this, local, episodes)
        searches = CatalogSearch(local, history, source, OfflineStore(this))
        searches.filters = CatalogFilters.parse(savedInstanceState?.getString("filters") ?: getSharedPreferences("browse", MODE_PRIVATE).getString("filters", "{}").orEmpty())
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (route == "player") detail?.let(::showDetail)
                else if (route != "catalog") showCatalog()
                else if (browse.back()) showCatalog()
                else { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
            }
        })
        browse.restore(savedInstanceState?.getString("view") ?: "discover", savedInstanceState?.getString("query") ?: "", savedInstanceState?.getInt("count", 24) ?: 24)
        SyncWork.schedule(this); studio.narto.android.offline.OfflineRetention.schedule(this)
        val previousRoute = savedInstanceState?.getString("route"); val series = savedInstanceState?.getString("slug")?.let(local::series)
        if (previousRoute == "pairing") showPairing()
        else if (series != null && previousRoute in listOf("detail", "player")) {
            if (previousRoute == "player") {
                restoreEpisode = savedInstanceState?.getInt("episode", 1)
                restoredPlaying = savedInstanceState?.getBoolean("playing", true) ?: true
            }
            open(series)
        } else showCatalog()
        if (route == "catalog" && source.catalogDue()) task({ source.loadMore() }) { displayCatalog() }
        SyncWork.now(this)
    }
    private fun show(surface: View) {
        setContentView(surface)
        ScreenInsets.apply(this, surface, route == "pairing")
    }
    private fun stopPlayer(preserveFullscreen: Boolean = false) { searches.cancel(); player?.release(preserveFullscreen); player = null; if (!preserveFullscreen) presentation.exit() }
    private fun showCatalog() {
        generation++; stopPlayer(); route = "catalog"; detail = null; selectedSlug = null; restoreEpisode = null
        if (browse.view == "downloads") {
            show(DownloadsScreen(this, local, { browse.go("discover"); showCatalog() }, { entry ->
                detail = episodes.detail(entry.slug); selectedSlug = entry.slug; play(entry.episode.number)
            }, { next -> browse.go(next); showCatalog() }).root); return
        }
        catalog = CatalogScreen(this, images, browse.query, browse.view, { value ->
            browse.query = value; browse.count = 24; searches.query(catalog!!, browse.view, browse.query, browse.count)
        }, { next -> browse.go(next); showCatalog() }, ::showPairing, ::open, {
            if (browse.home) { browse.more(); showCatalog(); return@CatalogScreen }
            browse.more()
            if (browse.query.isBlank() && browse.count > searches.catalogSize) task({ source.loadMore() }) { displayCatalog() }
            else displayCatalog()
        }, {
            FilterSheet(this, searches.filters, searches.facets) { filters ->
                searches.filters = filters; browse.count = 24
                getSharedPreferences("browse", MODE_PRIVATE).edit().putString("filters", filters.json()).apply()
                if (browse.home) browse.go("explore")
                showCatalog()
            }.show()
        }, { item ->
            if (item.offline != null) { detail = episodes.detail(item.series.slug) ?: Detail(item.series, listOf(item.offline.episode)); selectedSlug = item.series.slug; play(item.offline.episode.number) }
            else { restoreEpisode = item.episode; open(item.series) }
        })
        show(catalog!!.root); displayCatalog()
    }
    private fun displayCatalog(message: String = "") {
        if (route == "catalog") catalog?.let { searches.refresh(it, browse.view, browse.query, browse.count, message) }
    }
    private fun open(series: Series) {
        generation++; route = "detail"; stopPlayer(); catalog = null; selectedSlug = series.slug
        task({ source.detail(series.slug) }) {
            val number = restoreEpisode; restoreEpisode = null
            if (number != null) { detail = it; play(number) } else showDetail(it)
        }
        show(Theme.column(this, 20).apply { addView(Theme.text(this@MainActivity, "A carregar ${series.title}…")); addView(Controls.icon(this@MainActivity, R.drawable.ic_back, "Voltar", action = ::showCatalog)) })
    }
    private fun showDetail(value: Detail) {
        generation++; stopPlayer(); detail = value; route = "detail"
        val followed = history.follows().any { it.slug == value.series.slug && it.followed }
        show(DetailScreen(this, value, followed, history.progress().firstOrNull { it.slug == value.series.slug }, images, ::showCatalog, {
            history.follow(Follow(value.series.slug, !followed, System.currentTimeMillis())); SyncWork.now(this); showDetail(value)
        }, ::play, refresh = { task({ source.detail(value.series.slug, force = true) }) { fresh -> images.invalidate(); showDetail(fresh) } }).root)
    }
    private fun play(number: Int, renew: Boolean = false) {
        val current = detail ?: return
        if (!renew) recovery.reset()
        episodeNumber = number
        generation++; stopPlayer(true); route = "player"
        task({ studio.narto.android.offline.SavedPlayback.resolve(this,current,number,source,renew) }) { fresh ->
            detail = fresh
            val episode = fresh.episodes.firstOrNull { it.number == number && it.playable }
            if (episode == null) { toast("Vídeo público incompatível ou indisponível"); showDetail(fresh) }
            else {
                player = PlayerScreen(this, fresh, episode, history.resume(fresh.series.slug, number), {
                    history.record(it); SyncWork.now(this)
                }, { showDetail(fresh) }, { play(it) }, {
                    restoredPlaying = player?.shouldPlay() ?: true; play(number, true)
                }, restoredPlaying, recovery = recovery, presentation = presentation)
                restoredPlaying = true
                show(player!!.root); player!!.resumeFullscreen()
            }
        }
    }
    private fun showPairing() {
        generation++; stopPlayer(); catalog = null; route = "pairing"
        show(PairingScreen(this, DeviceVault(this), ::showCatalog, {
            scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Lê o QR da web Narto Studio")
                .setBeepEnabled(false).setOrientationLocked(true))
        }, { task({ SyncClient(this).sync() }) { toast("Históricos sincronizados"); showPairing() } }, {
            DeviceVault(this).forget(); SyncWork.cancel(this); showPairing()
        }).root)
    }
    private fun handleScan(raw: String) {
        val qr = runCatching { PairingQr.parse(raw) }.getOrNull()
        if (qr == null) { toast("QR inválido. Usa o QR de https://narto.local.com."); return }
        AlertDialog.Builder(this).setTitle("Emparelhar com ${qr.origin}?")
            .setMessage("O teu histórico e a tua lista serão trocados após confirmares o código na web.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Emparelhar") { _, _ ->
                task({ SyncClient(this).pair(qr) }) { showPairing(); SyncWork.schedule(this) }
            }.show()
    }
    private fun <T> task(work: () -> T, done: (T) -> Unit) {
        val expected = generation
        jobs.execute {
            val result = runCatching(work)
            main.post {
                if (!isDestroyed && expected == generation) result.fold(done) {
                    val message = when (it) { is SourceFailure, is SyncFailure -> it.message ?: "Sem ligação"; else -> "Não foi possível concluir. Tenta novamente." }
                    toast(message)
                    if (route == "catalog") displayCatalog(message)
                    if (route == "detail" || route == "player") detail?.let(::showDetail) ?: showCatalog()
                }
            }
        }
    }
    private fun toast(message: String) { Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
    override fun onSaveInstanceState(outState: Bundle) {
        player?.flush()
        outState.putString("filters", searches.filters.json())
        outState.putString("view", browse.view); outState.putString("query", browse.query); outState.putInt("count", browse.count)
        outState.putString("route", if (restoreEpisode != null) "player" else route)
        outState.putString("slug", selectedSlug)
        outState.putInt("episode", restoreEpisode ?: episodeNumber)
        outState.putBoolean("playing", if (stopped) restoredPlaying else player?.shouldPlay() ?: restoredPlaying)
        super.onSaveInstanceState(outState)
    }
    override fun onStart() { stopped = false; super.onStart() }
    override fun onStop() { restoredPlaying = player?.shouldPlay() ?: restoredPlaying; stopped = true; player?.pause(); super.onStop() }
    override fun onDestroy() { generation++; stopPlayer(); main.removeCallbacksAndMessages(null); jobs.shutdownNow(); searches.close(); source.close(); images.close(); local.close(); super.onDestroy() }
}
