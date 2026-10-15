import { ArrowUpRight, ShieldCheck } from "lucide-react";
export function Footer() {
  return (
    <footer className="border-t border-white/8">
      <div className="mx-auto flex max-w-[1500px] flex-wrap items-center justify-between gap-5 px-5 py-8 text-[11px] text-muted sm:px-10 lg:px-16">
        <p>
          <span className="font-semibold text-white/80">narto studio.</span>
          <span className="ml-4">Histórias que ficam contigo.</span>
        </p>
        <span className="flex items-center gap-2">
          <ShieldCheck size={14} /> Sem pop-ups. Sem distrações.
        </span>
        <a
          href="https://edge.narto-drama.com/?lang=pt-PT"
          target="_blank"
          rel="noreferrer"
          className="flex items-center gap-1"
        >
          Catálogo: Narto Drama <ArrowUpRight size={13} />
        </a>
      </div>
    </footer>
  );
}
