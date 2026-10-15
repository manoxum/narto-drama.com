function normalized(value: string) {
  return value
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLocaleLowerCase();
}
export function matchingWord(word: string, query: string) {
  const target = normalized(word);
  return normalized(query)
    .split(/[^\p{L}\p{N}]+/u)
    .filter((v) => v.length >= 3)
    .some((token) => {
      if (target.includes(token)) return true;
      if (Math.abs(target.length - token.length) > 1) return false;
      let a = 0,
        b = 0,
        edits = 0;
      while (a < target.length && b < token.length) {
        if (target[a] === token[b]) {
          a++;
          b++;
          continue;
        }
        if (++edits > 1) return false;
        if (target.length >= token.length) a++;
        if (token.length >= target.length) b++;
      }
      return edits + (target.length - a) + (token.length - b) <= 1;
    });
}
