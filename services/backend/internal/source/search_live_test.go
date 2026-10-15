package source

import (
	"context"
	"testing"
	"time"
)

func TestLiveTargetSearch(t *testing.T) {
	if !liveEnabled() {
		t.Skip("LIVE_SOURCE=1 required")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 30*time.Second)
	defer cancel()
	items, err := New().Search(ctx, "rejeitando as cindo destinadas")
	if err != nil {
		t.Fatal(err)
	}
	found := false
	for _, v := range items {
		if v.Slug == "rejeitando-as-cinco-destinadas" {
			found = true
		}
	}
	if !found {
		t.Fatalf("target absent from %d discovered titles", len(items))
	}
}
