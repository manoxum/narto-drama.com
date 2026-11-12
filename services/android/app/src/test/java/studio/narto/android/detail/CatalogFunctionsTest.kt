package studio.narto.android.detail

import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.offline.Download
import studio.narto.android.offline.DownloadPolicy

class CatalogFunctionsTest {
    @Test fun sourceShortcutUsesOnlyThePublicSeriesPage() {
        val series = Series("patrimonio-secreto-dublado", "Patrimônio Secreto(Dublado)")
        assertEquals("https://narto-drama.com/detail/watch/patrimonio-secreto-dublado?lang=pt-PT", SeriesSource.link(series))
        listOf("../other", "story?redirect=evil", "https://evil.test", "test space", "").forEach { slug ->
            assertTrue(runCatching { SeriesSource.link(series.copy(slug = slug)) }.isFailure)
        }
    }
    @Test fun shareContainsOnlyThePublicAppLinkAndTitle() {
        val series = Series("meu-dom-da-riqueza-dublado", "Meu Dom da Riqueza")
        assertEquals("https://narto.local.com/#series/series%3Ameu-dom-da-riqueza-dublado", SeriesShare.link(series))
        assertEquals("Meu Dom da Riqueza\n${SeriesShare.link(series)}", SeriesShare.text(series))
        assertTrue(SeriesShare.link(series.copy(slug = "test space")).endsWith("test%20space"))
    }
    @Test fun listAndGridUseTheSameCompleteOfflineEligibility() {
        val episode = Episode(2, "Episode 2", false, "", "", false, resolvedAt = 1)
        val saved = Download("story", episode, false, "ready", 1024, 1, watchedAt = 1)
        assertTrue(EpisodeAvailability.read(episode, saved, DownloadPolicy.WATCHED_RETENTION_MS).offline)
        val expired = EpisodeAvailability.read(episode, saved, DownloadPolicy.WATCHED_RETENTION_MS + 1)
        assertFalse(expired.offline); assertFalse(expired.enabled)
        assertTrue(EpisodeAvailability.read(episode, saved.copy(pinned = true), Long.MAX_VALUE).enabled)
        assertFalse(EpisodeAvailability.read(episode, saved.copy(state = "downloading"), 2).enabled)
        assertTrue(EpisodeAvailability.read(episode.copy(playable = true), null, 2).enabled)
    }
    @Test fun unresolvedSourceMetadataEnablesAnOnlineRenewalAttempt() {
        val pending = Episode(1, "Episode 1", false, "", "", false)
        val state = EpisodeAvailability.read(pending, null, 1)
        assertTrue(state.enabled)
        assertFalse(state.offline)
        assertFalse(EpisodeAvailability.read(pending.copy(resolvedAt = 1), null, 2).enabled)
    }
}
