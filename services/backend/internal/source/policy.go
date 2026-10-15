package source

import (
	"crypto/sha256"
	"fmt"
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
	return fmt.Sprintf("%x", sha256.Sum256([]byte("public-media-parser-v2\n"+strings.Join(canonical, "\n"))))
}
