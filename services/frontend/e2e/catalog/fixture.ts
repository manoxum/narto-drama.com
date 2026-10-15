import type { Page } from "@playwright/test";
import type { Series, Detail, LibraryEntry } from "../../src/catalog/contracts";
export const series: Series = {
  sid: "series:mafia",
  uid: "00000000-0000-4000-8000-000000000001",
  slug: "dobrado-a-inocente-amante-da-mafia",
  title: "(Dobrado)A Inocente Amante da Máfia",
  synopsis: "Uma história de encontros inesperados e segundas oportunidades.",
  poster: "https://img.nartodrama-api.online/poster/514522.jpg",
  tags: ["Romance", "Vingança"],
  episode_count: 2,
  source_url:
    "https://edge.narto-drama.com/detail/watch/dobrado-a-inocente-amante-da-mafia",
  refreshed_at: "2026-10-13T20:00:00Z",
};
export const detail: Detail = {
  ...series,
  episodes: [1, 2].map((number) => ({
    sid: `episode:mafia:${number}`,
    uid: `00000000-0000-4000-8000-00000000000${number + 1}`,
    number,
    title: `Episódio ${number}`,
    source_url: `${series.source_url}/${number}`,
    playable: true,
  })),
};
export async function mockAPI(page: Page) {
  let followed = false;
  let progress: Partial<LibraryEntry> = {};
  await page.route("**/api/**", async (route) => {
    const req = route.request(),
      url = new URL(req.url());
    let data: unknown = {};
    if (url.pathname === "/api/catalog") {
      const matches = series.title
        .toLocaleLowerCase()
        .includes((url.searchParams.get("q") ?? "").toLocaleLowerCase());
      data = {
        items: matches ? [series] : [],
        total: matches ? 1 : 0,
        page: 1,
        page_size: 24,
      };
    } else if (url.pathname === "/api/tags") data = series.tags;
    else if (url.pathname === "/api/facets")
      data = {
        genres: series.tags,
        years: [2025, 2024],
        views: false,
        popularity: false,
      };
    else if (url.pathname === "/api/sync/status")
      data = { state: "success", titles: 1, message: "Catálogo atualizado" };
    else if (url.pathname.startsWith("/api/series/")) data = detail;
    else if (url.pathname === "/api/library")
      data =
        followed || progress.episode_sid
          ? [
              {
                series,
                followed,
                episode_sid: "",
                episode_number: 0,
                position: 0,
                duration: 0,
                completed: false,
                updated_at: "2026-10-13T20:00:00Z",
                ...progress,
              },
            ]
          : [];
    else if (url.pathname.startsWith("/api/library/")) {
      followed = req.postDataJSON().followed;
      data = { followed };
    } else if (url.pathname.includes("/stream"))
      data = {
        url: "/__test__/clip.mp4",
        subtitle: "",
        hls: false,
        expires_at: "2026-10-13T21:00:00Z",
      };
    else if (url.pathname.startsWith("/api/progress/")) {
      const body = req.postDataJSON();
      progress = {
        ...body,
        episode_sid: decodeURIComponent(url.pathname.split("/").at(-1)!),
        episode_number: Number(url.pathname.split(":").at(-1)),
      };
      data = { saved: true };
    }
    await route.fulfill({ json: data });
  });
}
