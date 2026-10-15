export function CatalogIntro({
  error,
  running,
}: {
  error: boolean;
  running: boolean;
}) {
  return (
    <div className="mb-6 flex flex-wrap items-center justify-between gap-2 text-[11px] text-muted">
      <p>
        Pequenos episódios.{" "}
        <span className="text-white/75">Grandes emoções.</span>
      </p>
      <span className="flex items-center gap-1.5">
        <span
          className={`size-1.5 rounded-full ${error ? "bg-accent" : "bg-[#78b08d]"}`}
        />
        {running ? "A atualizar histórias" : "O teu cinema, ao teu ritmo"}
      </span>
    </div>
  );
}
