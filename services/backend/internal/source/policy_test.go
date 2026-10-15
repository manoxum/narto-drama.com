package source

import (
	"os"
	"regexp"
	"slices"
	"strings"
	"testing"
)

func TestDeploymentAndAndroidUseCurrentReviewedMediaHosts(t *testing.T) {
	read := func(path string) string {
		t.Helper()
		body, err := os.ReadFile("../../../../" + path)
		if err != nil {
			t.Fatal(err)
		}
		return string(body)
	}
	// Compose must defer its default to source.New, rather than freeze a second list.
	if !strings.Contains(read("compose.yml"), "MEDIA_HOSTS: ${MEDIA_HOSTS:-}") {
		t.Error("Compose overrides the reviewed adapter defaults")
	}
	if !strings.Contains(read(".env.example"), "\nMEDIA_HOSTS=\n") {
		t.Error("example configuration freezes the reviewed adapter defaults")
	}
	kotlin := strings.Split(strings.Split(read("services/android/app/src/main/java/studio/narto/android/source/Policy.kt"), "val mediaHosts = setOf(")[1], ")")[0]
	var native []string
	for _, match := range regexp.MustCompile(`"([a-z0-9.-]+)"`).FindAllStringSubmatch(kotlin, -1) {
		native = append(native, match[1])
	}
	web := New().MediaHosts
	slices.Sort(native)
	slices.Sort(web)
	if !slices.Equal(native, web) {
		t.Error("web and Android media policies differ")
	}
}

func TestPolicyFingerprintCanonicalAndSensitiveToHosts(t *testing.T) {
	a := MediaPolicy([]string{"wolftv.online", "stream-e1.narto-drama.com"})
	if a != MediaPolicy([]string{" STREAM-E1.NARTO-DRAMA.COM ", "wolftv.online", "wolftv.online"}) {
		t.Fatal("equivalent host sets changed cache policy")
	}
	if a == MediaPolicy([]string{"wolftv.online"}) {
		t.Fatal("host changes did not invalidate policy")
	}
	for _, raw := range []string{"https://dramabox-stream.narto-drama.com.evil.test/x", "https://ads.evil.test/x", "http://dramabox-stream.narto-drama.com/x", "https://user@dramabox-stream.narto-drama.com/x"} {
		if MediaURL(raw, New().MediaHosts) {
			t.Fatal("unapproved URL admitted", raw)
		}
	}
}

func TestSourceDomainAndEverySubdomainAreApprovedMedia(t *testing.T) {
	for _, raw := range []string{
		"https://narto-drama.com/video.mp4", "https://melolo2.narto-drama.com/e/v/example",
		"https://new-provider.narto-drama.com/video.m3u8", "https://cdn.new-provider.narto-drama.com/video.mp4",
		"https://CDN.NARTO-DRAMA.COM/video.mp4",
	} {
		if !MediaURL(raw, New().MediaHosts) {
			t.Error("source domain media rejected", raw)
		}
	}
	for _, raw := range []string{
		"https://narto-drama.com.evil.test/v", "https://evil-narto-drama.com/v",
		"https://narto-drama.com@evil.test/v", "https://user@narto-drama.com/v",
		"http://cdn.narto-drama.com/v", "https://cdn.narto-drama.com:444/v",
	} {
		if MediaURL(raw, New().MediaHosts) {
			t.Error("unsafe source media admitted", raw)
		}
	}
	// An explicitly restricted installation still controls its own media policy.
	if MediaURL("https://new-provider.narto-drama.com/v", []string{"wolftv.online"}) {
		t.Error("explicit media policy ignored")
	}
}
