package source

import "testing"

func TestSearchResponseDiscoveryContract(t *testing.T) {
	body := `{"ok":true,"items":[{"title":"Rejeitando as Cinco Destinadas","description":"Rael e as cinco irmãs","poster_url":"/assets/poster/740930.jpg","tags":["Lobisomem"],"url":"/detail/watch/rejeitando-as-cinco-destinadas?lang=pt-PT&from=search"},{"title":"Evil","url":"https://evil.test/detail/watch/evil"},{"title":"JavaScript","url":"javascript:alert(1)"}],"failed_providers":[]}`
	items, err := ParseSearch(body, "https://edge.narto-drama.com")
	if err != nil || len(items) != 1 || items[0].Slug != "rejeitando-as-cinco-destinadas" || items[0].Synopsis == "" || items[0].Poster != "https://edge.narto-drama.com/assets/poster/740930.jpg" {
		t.Fatal("search discovery failed", items, err)
	}
	if _, err = ParseSearch(`<html>Checking your browser</html>`, "https://edge.narto-drama.com"); err == nil {
		t.Fatal("invalid JSON accepted")
	}
	partial := `{"ok":true,"items":[{"title":"Rejeitando","url":"/detail/watch/rejeitando"}],"failed_providers":["unavailable"]}`
	if items, err := ParseSearch(partial, "https://edge.narto-drama.com"); err != ErrPartialSearch || len(items) != 1 {
		t.Fatal("partial response discarded usable items", err)
	}

}
