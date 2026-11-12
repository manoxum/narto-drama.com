import { useRef, type PointerEvent, type MouseEvent } from "react";
import { EpisodeSwipe } from "./episodeSwipe";

export function useEpisodeSwipe(change: (direction: -1 | 1) => void) {
  const gesture = useRef(new EpisodeSwipe());
  const pointers = useRef(new Set<number>());
  const suppressClickUntil = useRef(0);
  const point = (event: PointerEvent) => ({
    x: event.clientX,
    y: event.clientY,
  });
  return {
    onPointerDown(event: PointerEvent<HTMLDivElement>) {
      if (event.pointerType !== "touch") return;
      pointers.current.add(event.pointerId);
      gesture.current.cancel();
      if (pointers.current.size !== 1) return;
      const target = event.target as HTMLElement;
      if (target.closest("button,a,input,select,[role=slider]")) return;
      // Native video controls live in a closed shadow tree; reserve their strip.
      const video = event.currentTarget.querySelector("video");
      if (video && event.clientY >= video.getBoundingClientRect().bottom - 48)
        return;
      gesture.current.begin(point(event));
    },
    onPointerMove(event: PointerEvent<HTMLDivElement>) {
      if (!pointers.current.has(event.pointerId)) return;
      if (gesture.current.move(point(event))) {
        event.currentTarget.setPointerCapture(event.pointerId);
        suppressClickUntil.current = performance.now() + 400;
      }
    },
    onPointerUp(event: PointerEvent<HTMLDivElement>) {
      if (!pointers.current.delete(event.pointerId)) return;
      const direction = gesture.current.end(point(event));
      if (direction) {
        suppressClickUntil.current = performance.now() + 400;
        change(direction);
      }
    },
    onPointerCancel(event: PointerEvent<HTMLDivElement>) {
      pointers.current.delete(event.pointerId);
      gesture.current.cancel();
    },
    onLostPointerCapture(event: PointerEvent<HTMLDivElement>) {
      // Claiming a swipe transfers capture from the video to this surface.
      if (event.target === event.currentTarget) {
        pointers.current.delete(event.pointerId);
        gesture.current.cancel();
      }
    },
    onClickCapture(event: MouseEvent<HTMLDivElement>) {
      if (performance.now() < suppressClickUntil.current) {
        event.preventDefault();
        event.stopPropagation();
      }
    },
  };
}
