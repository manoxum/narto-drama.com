import { describe, expect, it } from "vitest";
import { matchingWord } from "./searchWords";
describe("correspondências apresentadas na pesquisa", () => {
  it("marca palavras com acentos e pequenos erros sem depender da ordem", () => {
    expect(matchingWord("Cinco", "destinadas cindo rejeitando")).toBe(true);
    expect(matchingWord("Vingança", "herdeira vinganca")).toBe(true);
    expect(matchingWord("Máfia", "mafia")).toBe(true);
    expect(matchingWord("Rael", "zzzzinexistente")).toBe(false);
  });
});
