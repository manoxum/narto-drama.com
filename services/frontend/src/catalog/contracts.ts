export interface Series {
  year?: number | null;
  audio?: string;
  status?: string;
  views?: number | null;
  popularity?: number | null;
  discovered_at?: string;
  match_score?: number;
  sid: string;
  uid: string;
  slug: string;
  title: string;
  synopsis: string;
  poster: string;
  tags: string[];
  episode_count: number;
  source_url: string;
  refreshed_at: string | null;
}
export interface Episode {
  sid: string;
  uid: string;
  number: number;
  title: string;
  source_url: string;
  playable: boolean;
}
export interface Detail extends Series {
  episodes: Episode[];
}
export interface CatalogPage {
  source_search?: string;
  items: Series[];
  total: number;
  page: number;
  page_size: number;
}
export interface SyncStatus {
  state: string;
  titles: number;
  message: string;
  started_at: string | null;
  finished_at: string | null;
}
export interface LibraryEntry {
  series: Series;
  followed: boolean;
  episode_sid: string;
  episode_number: number;
  position: number;
  duration: number;
  completed: boolean;
  updated_at: string;
}
export interface Stream {
  url: string;
  subtitle: string;
  hls: boolean;
  expires_at: string;
}
