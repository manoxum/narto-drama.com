package source

import "testing"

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
