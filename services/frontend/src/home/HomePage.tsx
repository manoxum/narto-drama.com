import { Hero, SeriesCard } from "../catalog";
import type { Series, LibraryEntry } from "../catalog/contracts";
import type { Entry } from "../offline/database";
import { ContinueRow } from "../library";
import { Carousel } from "./Carousel";
import { OfflineRow } from "./OfflineRow";
import { useHomeCatalog } from "./useHomeCatalog";
import { recentHistory } from "./sections";
export function HomePage({
  hero,
  genres,
  entries,
  downloads,
  open,
  play,
  follow,
  followed,
  busy,
}: {
  hero?: Series;
  genres: string[];
  entries: LibraryEntry[];
  downloads: Entry[];
  open: (series: Series) => void;
  play: (entry: Entry) => void;
  follow: (sid: string) => void;
  followed: (sid: string) => boolean;
  busy: string;
}) {
  const shelves = useHomeCatalog(genres);
  const saved = entries
    .filter((entry) => entry.followed)
    .map((entry) => entry.series)
    .slice(0, 20);
  const history = recentHistory(entries)
    .map((entry) => entry.series)
    .slice(0, 20);
  const cards = (items: Series[]) =>
    items.map((series) => (
      <SeriesCard
        key={series.sid}
        series={series}
        open={open}
        follow={follow}
        followed={followed(series.sid)}
        busy={busy === series.sid}
      />
    ));
  return (
    <>
      <ContinueRow entries={entries} open={open} />
      <OfflineRow entries={downloads} pinned play={play} />
      {saved.length > 0 && (
        <Carousel
          title="Minha lista"
          description="Histórias que guardaste para mais tarde"
        >
          {cards(saved)}
        </Carousel>
      )}
      <OfflineRow entries={downloads} pinned={false} play={play} />
      {history.length > 0 && (
        <Carousel
          title="Vistas recentemente"
          description="Volta às histórias que já conheces"
        >
          {cards(history)}
        </Carousel>
      )}
      {hero && (
        <div className="mt-8">
          <Hero
            series={hero}
            open={open}
            follow={() => follow(hero.sid)}
            followed={followed(hero.sid)}
            busy={busy === hero.sid}
          />
        </div>
      )}
      {shelves.map((shelf) => (
        <Carousel key={shelf.title} title={shelf.title}>
          {cards(shelf.items)}
        </Carousel>
      ))}
    </>
  );
}
