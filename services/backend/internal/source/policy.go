package source

import (
	"crypto/sha256"
	"fmt"
	"net/url"
	"sort"
	"strings"
)

// MediaPolicy invalidates cached decisions when the parser or allowed CDNs change.
func MediaPolicy(hosts []string) string {
	unique := map[string]bool{}
	for _, host := range hosts {
		host = strings.ToLower(strings.TrimSpace(host))
		if host != "" {
			unique[host] = true
		}
	}
	canonical := make([]string, 0, len(unique))
	for host := range unique {
		canonical = append(canonical, host)
	}
	sort.Strings(canonical)
	return fmt.Sprintf("%x", sha256.Sum256([]byte("public-media-parser-v5-hls-variants\n"+strings.Join(canonical, "\n"))))
}

// Source subtitle tickets are root-relative; resolve before applying the same media policy.
func SubtitleURL(raw string, hosts []string) string {
	if strings.TrimSpace(raw) == "" {
		return ""
	}
	u, err := url.Parse(raw)
	if err != nil {
		return ""
	}
	base, _ := url.Parse("https://edge.narto-drama.com")
	resolved := base.ResolveReference(u).String()
	if !MediaURL(resolved, hosts) {
		return ""
	}
	return resolved
}

func HLSMedia(raw string) bool {
	u, err := url.Parse(raw)
	if err != nil {
		return false
	}
	path := strings.ToLower(u.Path)
	return strings.Contains(path, ".m3u8") ||
		(MediaURL(raw, []string{"narto-drama.com"}) && strings.HasPrefix(path, "/e/m/"))
}
