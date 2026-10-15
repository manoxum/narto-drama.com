export function SearchStatus({
  state,
  sort,
}: {
  state?: string;
  sort?: string;
}) {
  return (
    <div
      role="status"
      className="mb-5 flex flex-wrap items-center gap-x-4 gap-y-2 text-xs text-muted"
    >
      {!sort ? (
        <span>Ordenados por relevância · título e sinopse</span>
      ) : (
        <span>Correspondências · ordenação escolhida</span>
      )}
      {state === "unavailable" ? (
        <span className="text-accent">
          A fonte não respondeu. Resultados do catálogo guardado.
        </span>
      ) : state === "partial" ? (
        <span className="text-accent">
          Algumas fontes não responderam. Resultados disponíveis abaixo.
        </span>
      ) : state === "updated" ? (
        <span>Novas correspondências encontradas na fonte</span>
      ) : null}
    </div>
  );
}
