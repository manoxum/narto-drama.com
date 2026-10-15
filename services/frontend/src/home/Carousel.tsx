import {
  Children,
  useEffect,
  useId,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";

export function Carousel({
  title,
  description,
  children,
  wide = false,
  action,
}: {
  title: string;
  description?: string;
  children: ReactNode;
  wide?: boolean;
  action?: ReactNode;
}) {
  const id = useId();
  const ref = useRef<HTMLUListElement>(null);
  const [edges, setEdges] = useState({ start: true, end: true });
  useEffect(() => {
    const list = ref.current;
    if (!list) return;
    const update = () =>
      setEdges({
        start: list.scrollLeft <= 2,
        end: list.scrollLeft + list.clientWidth >= list.scrollWidth - 2,
      });
    const observer = new ResizeObserver(update);
    observer.observe(list);
    update();
    list.addEventListener("scroll", update, { passive: true });
    return () => {
      observer.disconnect();
      list.removeEventListener("scroll", update);
    };
  }, [children]);
  const move = (direction: number) =>
    ref.current?.scrollBy({
      left: direction * ref.current.clientWidth * 0.85,
      behavior: matchMedia("(prefers-reduced-motion: reduce)").matches
        ? "instant"
        : "smooth",
    });
  if (!Children.count(children)) return null;
  return (
    <section aria-labelledby={id} className="mt-9 min-w-0">
      <div className="mb-4 flex items-end justify-between gap-3">
        <div className="min-w-0">
          <h2
            id={id}
            className="text-lg font-semibold tracking-tight sm:text-xl"
          >
            {title}
          </h2>
          {description && (
            <p className="mt-1 text-xs text-muted">{description}</p>
          )}
        </div>
        <div className="flex shrink-0 items-center gap-1">
          {action}
          {[-1, 1].map((direction) => (
            <button
              key={direction}
              aria-label={`${direction < 0 ? "Anterior" : "Seguinte"}: ${title}`}
              disabled={direction < 0 ? edges.start : edges.end}
              onClick={() => move(direction)}
              className="flex size-11 items-center justify-center rounded-lg text-muted transition hover:bg-white/5 hover:text-white disabled:opacity-25"
            >
              {direction < 0 ? (
                <ChevronLeft size={19} />
              ) : (
                <ChevronRight size={19} />
              )}
            </button>
          ))}
        </div>
      </div>
      <ul
        ref={ref}
        tabIndex={0}
        aria-label={`Carrossel: ${title}`}
        className="flex min-w-0 snap-x snap-mandatory gap-3 overflow-x-auto overscroll-x-contain pb-3 outline-none focus-visible:ring-1 focus-visible:ring-accent sm:gap-5"
      >
        {Children.map(children, (child) => (
          <li
            className={`shrink-0 snap-start ${wide ? "w-[270px] sm:w-[320px]" : "w-[144px] sm:w-[176px]"}`}
          >
            {child}
          </li>
        ))}
      </ul>
    </section>
  );
}
