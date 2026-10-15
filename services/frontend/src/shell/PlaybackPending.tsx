import { LoaderCircle } from "lucide-react";
export function PlaybackPending() {
  return (
    <div
      role="status"
      className="fixed inset-0 z-40 flex items-center justify-center bg-black/95"
    >
      <LoaderCircle className="animate-spin text-accent" />
    </div>
  );
}
