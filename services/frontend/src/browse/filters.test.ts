import { describe, expect, it } from "vitest";
import { arrange, matches, parameters, filterCount } from "./filters";
import { series } from "../../e2e/catalog/fixture";
const a = {
  ...series,
  sid: "series:a",
  title: "Alfa",
  year: 2025,
  audio: "dubbed",
  status: "completed",
  views: 40,
  popularity: 8.5,
  episode_count: 80,
};
const b = {
  ...series,
  sid: "series:b",
  title: "Beta",
  tags: ["Fantasia"],
  year: 2024,
  audio: "original",
  status: "ongoing",
  views: 90,
  popularity: 9.1,
  episode_count: 20,
};
const c = { ...series, sid: "series:c", title: "Gama", episode_count: 0 };
const base = { genres: [], audio: "", year: "", status: "", sort: "" };
describe("advanced catalog controls", () => {
  it("combines OR genres and AND fields, including unknown values", () => {
    const filters = {
      ...base,
      genres: ["Romance", "Fantasia"],
      audio: "dubbed",
      year: "2025",
      status: "completed",
    };
    expect(arrange([c, b, a], filters)).toEqual([a]);
    expect(filterCount(filters)).toBe(5);
    expect(
      matches(c, { ...base, audio: "unknown", year: "-1", status: "unknown" }),
    ).toBe(true);
    expect(matches(b, { ...base, year: "-1" })).toBe(false);
  });
  it("whitelisted orderings put unknown metrics last and paginate deterministically", () => {
    for (const [sort, expected] of Object.entries({
      views: [b, a, c],
      popular: [b, a, c],
      longest: [a, b, c],
      shortest: [b, a, c],
      year: [a, b, c],
      title: [a, b, c],
      title_desc: [c, b, a],
    })) {
      expect(arrange([c, b, a], { ...base, sort })).toEqual(expected);
    }
    expect(arrange([c, b, a], base)).toEqual([c, b, a]);
  });
  it("encodes repeated genres and search without changing their contents", () => {
    const p = parameters(
      {
        ...base,
        genres: ["A&B", "Romance"],
        audio: "dubbed",
        year: "2025",
        status: "completed",
        sort: "longest",
      },
      "destinadas & cinco",
      2,
    );
    expect(p.getAll("genre")).toEqual(["A&B", "Romance"]);
    expect(p.get("q")).toBe("destinadas & cinco");
    expect(p.get("page")).toBe("2");
    expect(p.get("sort")).toBe("longest");
    expect(p.get("year")).toBe("2025");
  });
});
