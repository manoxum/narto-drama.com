const software = new WeakMap<HTMLVideoElement, string>();
export function needsMP4Decoder(video: HTMLVideoElement, episode: string) {
  return software.get(video) === episode;
}
export function watchMP4Frames(
  video: HTMLVideoElement,
  episode: string,
  retry: () => void,
) {
  let attempted = false;
  const recover = () => {
    if (attempted) return;
    attempted = true;
    software.set(video, episode);
    retry();
  };
  const frames = () => {
    if (
      video.currentTime >= 2 &&
      video.readyState >= 2 &&
      video.videoWidth === 0
    )
      recover();
  };
  const error = (event: Event) => {
    if (video.error && [3, 4].includes(video.error.code)) {
      event.stopImmediatePropagation();
      recover();
    }
  };
  video.addEventListener("timeupdate", frames);
  video.addEventListener("error", error, true);
  return () => {
    video.removeEventListener("timeupdate", frames);
    video.removeEventListener("error", error, true);
  };
}
