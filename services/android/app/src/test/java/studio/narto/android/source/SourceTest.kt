package studio.narto.android.source

import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Series

class SourceTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    @Test fun reportedPatrimonioTitleSelectsPublicHlsForDetailAndRenewal() {
        val body = fixture("patrimonio-renewal.json").trim()
        val episode = DetailParser.renewed(body, 1)
        assertTrue("Public HLS alternatives must prevent the incompatible-format error", episode.playable)
        assertEquals("https://stream.narto-drama.com/e/m/public-720", episode.media)
        assertTrue(episode.hls)
        val detail = DetailParser.parse("const episodeItemsRaw = [$body];", Series("patrimonio-secreto-dublado", "Story"))
        assertTrue(detail.episodes.single().playable)
        assertEquals(episode.media, detail.episodes.single().media)
        assertTrue(detail.episodes.single().hls)
    }
    @Test fun publicRelativeSubtitleSurvivesDetailAndRenewal() {
        val body = fixture("subtitle-renewal.json").trim()
        val episode = DetailParser.renewed(body, 1)
        assertEquals("https://edge.narto-drama.com/e/s/public-portuguese", episode.subtitle)
        val detail = DetailParser.parse("const episodeItemsRaw = [$body];", Series("story", "Story"))
        assertEquals(episode.subtitle, detail.episodes.single().subtitle)
    }
    @Test fun subtitleFallbackPrefersPortugueseAndKeepsHostRestrictions() {
        val body = """{"ok":true,"episode_number":1,"multi_subtitles":[{"language_code":"en","is_default":true,"subtitle_url":"/e/s/english"},{"language_code":"pt-PT","subtitle_url":"/e/s/portuguese"}]}"""
        assertEquals("https://edge.narto-drama.com/e/s/portuguese", DetailParser.renewed(body,1).subtitle)
        listOf("", "http://edge.narto-drama.com/e/s/a", "//evil.test/s.vtt", "https://user@edge.narto-drama.com/e/s/a",
            "https://edge.narto-drama.com:443/e/s/a", "javascript:alert(1)", "https://edge.narto-drama.com.evil.test/s.vtt").forEach {
            assertEquals("",Policy.subtitle(it))
        }
    }
    @Test fun explicitEmptyDetailIsMetadataNotContractFailure() {
        val html = fixture("empty-detail.html")
        val detail = DetailParser.parse(html, Series("empty", "História"))
        assertTrue(detail.episodes.isEmpty())
        assertEquals("Sinopse de teste", detail.series.synopsis)
        listOf(html.replace("Episódios (0)", "Episódios (10)"),
            html.replace("movie-title", "unknown-title"),
            html.replace("Nenhum episódio disponível para este filme.", "A carregar...")).forEach {
            assertTrue(runCatching { DetailParser.parse(it, Series("empty", "História")) }.isFailure)
        }
    }
    @Test fun opaqueSourceManifestIsHlsEvenWhenTheSourceFlagIsFalse() {
        val episode = DetailParser.renewed("""{"ok":true,"episode_number":1,"play_url":"https://stream-e1.narto-drama.com/e/m/public-manifest","direct_play_is_hls":false}""", 1)
        assertTrue(episode.playable); assertTrue(episode.hls)
        assertFalse(Policy.hls("https://melolo2.narto-drama.com/e/v/public-example"))
        assertFalse(Policy.hls("https://evil.test/e/m/public-example"))
    }
    @Test fun reportedStepfatherTitlePublicMp4ForDetailAndRenewal() {
        val body = fixture("melolo-renewal.json").trim()
        val episode = DetailParser.renewed(body, 1)
        assertTrue(episode.playable); assertFalse(episode.hls)
        assertEquals("https://melolo2.narto-drama.com/e/v/public-example", episode.media)
        val html = "const episodeItemsRaw = [" + body.dropLast(1) + ",\"route_episode_number\":1,\"is_playable\":true}];"
        val detail = DetailParser.parse(html, Series("dublado-eu-nao-serei-padrasto", "Story"))
        assertTrue(detail.episodes.single().playable); assertEquals(episode.media, detail.episodes.single().media)
    }
    @Test fun approvedHostsAndAdversarialUrls() {
        for (host in Policy.mediaHosts) {
            assertTrue(Policy.media("https://$host/video.mp4"))
            assertTrue(Policy.media("https://cdn.$host/video.m3u8"))
            assertFalse(Policy.media("https://$host.evil.test/video.mp4"))
        }
        listOf("http://stream-e1.narto-drama.com/v", "https://user@stream-e1.narto-drama.com/v",
            "https://stream-e1.narto-drama.com:443/v", "https://127.0.0.1/v").forEach { assertFalse(Policy.media(it)) }
        assertNull(Policy.slug("https://evil.test/detail/watch/story"))
        assertNull(Policy.slug("https://edge.narto-drama.com/detail/watch/../../admin"))
    }
    @Test fun sourceDomainAndFutureSubdomainsAreApprovedMedia() {
        listOf("narto-drama.com", "new-provider.narto-drama.com", "cdn.new-provider.narto-drama.com", "CDN.NARTO-DRAMA.COM").forEach {
            assertTrue(Policy.media("https://$it/video.mp4"))
        }
        listOf("https://evil-narto-drama.com/v", "https://narto-drama.com.evil.test/v",
            "https://narto-drama.com@evil.test/v", "https://user@narto-drama.com/v",
            "http://cdn.narto-drama.com/v", "https://cdn.narto-drama.com:444/v").forEach { assertFalse(Policy.media(it)) }
    }
    @Test fun titleCoverageOutranksSynopsisAndToleratesTypo() {
        val correct = Series("correct", "Rejeitando as Cinco Destinadas")
        val synopsis = Series("other", "Uma Outra História", "Rejeitando as cinco destinadas")
        val random = Series("random", "Amor em Conflito")
        assertEquals(correct, Ranking.rank("rejeitando as cindo destinadas", listOf(random, synopsis, correct)).first())
        assertEquals(correct, Ranking.rank("DESTINADAS cinco rejeitando", listOf(synopsis, correct)).first())
        assertEquals(Ranking.normalize("A RAINHA É ÚNICA"), Ranking.normalize("a rainha e unica"))
    }
    @Test fun sharedCatalogAndEpisodeContracts() {
        val page = CatalogParser.page(fixture("catalog.html"))
        assertEquals(2, page.items.size); assertEquals(55, page.items.first().episodeCount)
        assertTrue(page.next!!.contains("page=2"))
        val detail = DetailParser.parse(fixture("detail.html"), Series("story", "Story"))
        assertEquals("Sinopse de teste", detail.series.synopsis)
        assertEquals(2, detail.episodes.size); assertTrue(detail.episodes.all { it.playable && it.hls })
    }
    @Test fun sourceOwnedStreamsPreferredAndUnsupportedResourcesRejected() {
        fun episode(extra: String) = "<script>const episodeItemsRaw = [{\"route_episode_number\":1,\"title\":\"One\",\"play_url\":\"https://ads.example/v\",\"is_playable\":true,$extra}]; window.evil();</script>"
        val hls = DetailParser.parse(episode("\"direct_play_url\":\"https://stream-e1.narto-drama.com/playlist.m3u8\""), Series("story", "Story"))
        assertTrue(hls.episodes.first().playable); assertTrue(hls.episodes.first().hls)
        val mp4 = DetailParser.parse(episode("\"direct_play_url\":\"https://dramabox-stream.narto-drama.com/video.mp4\""), Series("story", "Story"))
        assertTrue(mp4.episodes.first().playable); assertFalse(mp4.episodes.first().hls)
        val encrypted = DetailParser.parse(episode("\"direct_play_url\":\"https://dramabox-stream.narto-drama.com/video.encrypt.mp4\""), Series("story", "Story"))
        assertFalse(encrypted.episodes.first().playable)
        val audio = DetailParser.parse(episode("\"direct_play_url\":\"https://dramabox-stream.narto-drama.com/video.mp4\",\"direct_audio_url\":\"audio\""), Series("story", "Story"))
        assertFalse(audio.episodes.first().playable)
    }
    @Test fun sharedPublicRenewalSelectsCompatibleHdAndMatchesEpisode() {
        val body = fixture("renewal.json")
        val episode = DetailParser.renewed(body, 1)
        assertTrue(episode.playable); assertFalse(episode.hls); assertTrue(episode.resolvedAt > 0)
        assertEquals("https://moviebox-edge.narto-drama.com/hd/video.mp4", episode.media)
        assertEquals("${Policy.BASE}/detail/watch/story/2/refresh-source?lang=pt-PT&force=1", Policy.renewal("story", 2))
        assertTrue(runCatching { DetailParser.renewed(body, 2) }.isFailure)
        assertFalse(Policy.media("https://moviebox-edge.narto-drama.com.evil.test/video.mp4"))
    }
    @Test(expected = IllegalArgumentException::class) fun duplicateEpisodesRejected() {
        DetailParser.parse("const episodeItemsRaw = [{\"route_episode_number\":1},{\"route_episode_number\":1}];", Series("s", "Story"))
    }
    @Test fun reportedWealthTitleUsesReviewedCorsHlsForDetailAndRenewal() {
        val body = fixture("wealth-renewal.json").trim()
        val episode = DetailParser.renewed(body, 1)
        assertTrue(episode.playable); assertTrue(episode.hls)
        assertEquals("https://stream.narto-drama.com/public/playlist.m3u8", episode.media)
        val html = "const episodeItemsRaw = [" + body.dropLast(1) + ",\"route_episode_number\":1,\"is_playable\":true}];"
        val detail = DetailParser.parse(html, Series("meu-dom-da-riqueza", "Meu Dom da Riqueza"))
        assertTrue(detail.episodes.single().playable); assertEquals(episode.media, detail.episodes.single().media)
        assertFalse(Policy.media("https://video-v1.mydramawave.com/v.m3u8"))
    }
}
