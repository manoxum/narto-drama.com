export type SwipePoint = { x: number; y: number };

export class EpisodeSwipe {
  private start: SwipePoint | null = null;

  begin(point: SwipePoint) {
    this.start = point;
  }

  cancel() {
    this.start = null;
  }

  move(point: SwipePoint) {
    if (!this.start) return false;
    const x = Math.abs(point.x - this.start.x);
    const y = Math.abs(point.y - this.start.y);
    if (x > 16 && x >= y) this.cancel();
    return this.start !== null && y >= 56 && y > x * 1.5;
  }

  end(point: SwipePoint): -1 | 0 | 1 {
    const start = this.start;
    const vertical = this.move(point);
    this.cancel();
    return vertical && start ? (point.y < start.y ? 1 : -1) : 0;
  }
}
