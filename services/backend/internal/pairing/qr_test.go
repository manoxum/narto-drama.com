package pairing

import (
	"net/url"
	"strings"
	"testing"
)

func TestQRKeepsTLSAuthorityAndLimitsPrivateAddressHints(t *testing.T) {
	token := strings.Repeat("a", 64)
	value, err := QR("https://narto.local.com", token, "192.168.100.249")
	if err != nil {
		t.Fatal(err)
	}
	parsed, _ := url.Parse(value)
	q := parsed.Query()
	if q.Get("origin") != "https://narto.local.com" || q.Get("address") != "192.168.100.249" || q.Get("ticket") != token {
		t.Fatal("QR authority or hint changed")
	}
	for _, address := range []string{"127.0.0.1", "169.254.169.254", "8.8.8.8", "::1", "192.168.1.1:8080"} {
		if _, err = QR("https://narto.local.com", token, address); err != ErrDenied {
			t.Fatalf("unsafe hint %s accepted", address)
		}
	}
	for _, origin := range []string{"http://narto.local.com", "https://user@narto.local.com", "https://narto.local.com.evil.test", "https://narto.local.com/api", "https://narto.local.com:8080"} {
		if _, err = QR(origin, token, ""); err != ErrDenied {
			t.Fatalf("unsafe origin %s accepted", origin)
		}
	}
}
