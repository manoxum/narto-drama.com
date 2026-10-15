import { lazy, Suspense, useState } from "react";
import { CatalogIntro } from "./CatalogIntro";
import { CatalogNotice } from "./CatalogNotice";
import { useCatalog, DetailDialog, useSelection } from "../catalog";
import type { Detail, Episode } from "../catalog";
import { useLibrary } from "../library";
import { Footer } from "./Footer";
import { Header } from "./Header";
import type { View } from "./Header";
import { CatalogSection } from "./CatalogSection";
import { PlaybackPending } from "./PlaybackPending";
import { HomePage } from "../home/HomePage";
import { useDownloads } from "../offline/useDownloads";
import { DownloadsPanel } from "../offline/DownloadsPanel";
const PairingDialog = lazy(() =>
  import("../pairing/PairingDialog").then((module) => ({
    default: module.PairingDialog,
  })),
);
const PlayerDialog = lazy(() => import("../playback/PlayerDialog"));
import { arrange, filterCount } from "../browse/filters";
import { useFilters } from "../browse/useFilters";
export function Studio() {
  const offline = useDownloads();
  const [pairing, setPairing] = useState(false);
  const [view, setView] = useState<View>("discover");
  const [query, setQuery] = useState("");
  const [filters, setFilters] = useFilters();
  const [page, setPage] = useState(1);
  const { selected, open, close } = useSelection();
  const [playing, setPlaying] = useState<{
    detail: Detail;
    episode: Episode;
  } | null>(null);
  const catalog = useCatalog(query, filters, page);
  const library = useLibrary(view === "discover" ? "" : query);
  const navigate = (v: View) => {
    setView(v);
    setQuery("");
    setPage(1);
  };
  const items =
    view === "discover"
      ? (catalog.data?.items ?? [])
      : arrange(
          (query.trim() ? library.matches : library.entries)
            .filter((v) => (view === "list" ? v.followed : !!v.episode_sid))
            .map((v) => v.series),
          filters,
        );
  const hero =
    catalog.data?.items.find(
      (v) => v.slug === "dobrado-a-inocente-amante-da-mafia",
    ) ?? catalog.data?.items[0];
  const entry = selected
    ? library.entries.find((v) => v.series.sid === selected.sid)
    : undefined;
  const home =
    view === "discover" &&
    !query &&
    !filterCount(filters) &&
    !filters.sort &&
    page === 1;
  const title = query
    ? `Resultados para “${query}”`
    : view === "list"
      ? "Histórias para mais tarde"
      : view === "history"
        ? "As histórias que já começaste"
        : "Encontra o teu próximo drama";
  return (
    <>
      <Header
        onPair={() => setPairing(true)}
        view={view}
        onView={navigate}
        query={query}
        onQuery={(v) => {
          setQuery(v);
          setPage(1);
        }}
        count={library.entries.filter((v) => v.followed).length}
      />
      <main className="mx-auto max-w-[1500px] px-5 pb-16 pt-7 sm:px-10 lg:px-16">
        <DownloadsPanel
          items={offline.items}
          readError={offline.error}
          play={(entry) =>
            setPlaying({ detail: entry.detail, episode: entry.episode })
          }
        />
        <CatalogIntro
          error={!!catalog.error}
          running={catalog.status?.state === "running"}
        />
        <CatalogNotice
          error={catalog.error || library.error}
          status={catalog.status}
          searching={!!query}
          retry={() => {
            catalog.reload();
            void library.reload();
          }}
        />
        <CatalogSection
          carousel={home}
          items={items}
          query={query}
          sourceSearch={catalog.data?.source_search}
          title={title}
          total={
            view === "discover" ? (catalog.data?.total ?? 0) : items.length
          }
          facets={catalog.facets}
          filters={filters}
          setFilters={(v) => {
            setFilters(v);
            setPage(1);
          }}
          page={page}
          pages={
            view === "discover" ? Math.ceil((catalog.data?.total ?? 0) / 24) : 1
          }
          setPage={setPage}
          loading={
            view === "discover"
              ? catalog.loading
              : !!query && library.searchLoading
          }
          open={open}
          follow={(key) => void library.follow(key)}
          followed={library.followed}
          busy={library.busy}
        >
          {home && (
            <HomePage
              hero={hero}
              genres={catalog.facets.genres}
              entries={library.entries}
              downloads={offline.items}
              open={open}
              play={(entry) =>
                setPlaying({ detail: entry.detail, episode: entry.episode })
              }
              follow={(key) => void library.follow(key)}
              followed={library.followed}
              busy={library.busy}
            />
          )}
        </CatalogSection>
      </main>
      <Footer />
      {pairing ? (
        <Suspense fallback={null}>
          <PairingDialog
            close={() => {
              setPairing(false);
              void library.reload();
            }}
            changed={library.reload}
          />
        </Suspense>
      ) : null}
      {selected && !playing ? (
        <DetailDialog
          key={selected.sid}
          series={selected}
          close={() => {
            close();
            catalog.reload();
          }}
          play={(detail, episode) => setPlaying({ detail, episode })}
          follow={() => void library.follow(selected.sid)}
          followed={library.followed(selected.sid)}
          busy={library.busy === selected.sid}
          entry={entry}
        />
      ) : null}
      {playing ? (
        <Suspense fallback={<PlaybackPending />}>
          <PlayerDialog
            detail={playing.detail}
            initial={playing.episode}
            entry={library.entries.find(
              (v) => v.series.sid === playing.detail.sid,
            )}
            close={() => {
              setPlaying(null);
              void library.reload();
            }}
          />
        </Suspense>
      ) : null}
    </>
  );
}
