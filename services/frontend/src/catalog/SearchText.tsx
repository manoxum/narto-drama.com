import { matchingWord } from "./searchWords";
export function SearchText({ text, query }: { text: string; query: string }) {
  return (
    <>
      {text.split(/([\p{L}\p{N}]+)/u).map((part, index) =>
        matchingWord(part, query) ? (
          <mark
            key={index}
            className="rounded-sm bg-accent/15 px-0.5 text-inherit"
          >
            {part}
          </mark>
        ) : (
          part
        ),
      )}
    </>
  );
}
