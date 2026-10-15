package source

import "os"

func liveEnabled() bool { return os.Getenv("LIVE_SOURCE") == "1" }
