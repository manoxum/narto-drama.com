package pairing

import (
	"net/netip"
	"net/url"
	"strings"
)

// QR carries a private address hint without changing the HTTPS authority or TLS identity.
func QR(origin, token, address string) (string, error) {
	u, err := url.Parse(origin)
	if err != nil || u.Scheme != "https" || u.User != nil || (u.Port() != "" && u.Port() != "443") || u.RawQuery != "" || u.Fragment != "" || (u.Path != "" && u.Path != "/") || !ValidToken(token) {
		return "", ErrDenied
	}
	host := strings.ToLower(u.Hostname())
	if host != "narto.local.com" && !strings.HasSuffix(host, ".narto.local.com") {
		return "", ErrDenied
	}
	q := url.Values{"v": {"1"}, "origin": {strings.TrimSuffix(origin, "/")}, "ticket": {token}}
	if address != "" {
		parsed, e := netip.ParseAddr(address)
		if e != nil || !parsed.Is4() || !parsed.IsPrivate() {
			return "", ErrDenied
		}
		q.Set("address", parsed.String())
	}
	return "narto://pair?" + q.Encode(), nil
}
