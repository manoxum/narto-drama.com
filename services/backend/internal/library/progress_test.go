package library

import (
	"math"
	"testing"
)

func TestProgressBounds(t *testing.T) {
	for _, v := range []Progress{{Position: -1, Duration: 10}, {Position: 11, Duration: 10}, {Position: 0, Duration: 0}, {Position: 0, Duration: 90000}, {Position: math.NaN(), Duration: 10}, {Position: 0, Duration: math.Inf(1)}} {
		if ValidProgress(v) {
			t.Fatal(v)
		}
	}
	if !ValidProgress(Progress{Position: 5, Duration: 10}) {
		t.Fatal("valid rejected")
	}
}
