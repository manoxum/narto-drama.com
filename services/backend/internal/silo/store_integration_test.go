package silo

import (
	"bytes"
	"context"
	"github.com/google/uuid"
	"io"
	"net/http"
	"os"
	"testing"
)

func TestSiloPrivatePersistentObjectsAndSeek(t *testing.T) {
	endpoint := os.Getenv("TEST_SILO_ENDPOINT")
	if endpoint == "" {
		t.Skip("TEST_SILO_ENDPOINT required")
	}
	ctx := context.Background()
	bucket := "narto-test-" + uuid.NewString()
	store, err := Open(ctx, endpoint, os.Getenv("TEST_SILO_USER"), os.Getenv("TEST_SILO_PASSWORD"), bucket, false)
	if err != nil {
		t.Fatal("Silo setup failed")
	}
	defer store.Client.RemoveBucket(ctx, bucket)
	defer store.Delete(ctx, "episode/")
	if err = store.Put(ctx, "episode/video.mp4", bytes.NewReader([]byte("0123456789")), 10, "video/mp4"); err != nil {
		t.Fatal("object upload failed")
	}
	reopened, err := Open(ctx, endpoint, os.Getenv("TEST_SILO_USER"), os.Getenv("TEST_SILO_PASSWORD"), bucket, false)
	if err != nil {
		t.Fatal("Silo reopen failed")
	}
	reader, err := reopened.Open(ctx, "episode/video.mp4")
	if err != nil {
		t.Fatal("persisted object missing")
	}
	if _, err = reader.Seek(3, io.SeekStart); err != nil {
		t.Fatal("range seek failed")
	}
	data, err := io.ReadAll(reader)
	reader.Close()
	if err != nil || string(data) != "3456789" {
		t.Fatal("object range incorrect")
	}
	response, err := http.Get("http://" + endpoint + "/" + bucket + "/episode/video.mp4")
	if err != nil {
		t.Fatal("anonymous access check failed")
	}
	response.Body.Close()
	if response.StatusCode != http.StatusForbidden {
		t.Fatal("shared object bucket is not private")
	}
	if err = store.Delete(ctx, "episode/"); err != nil {
		t.Fatal("object cleanup failed")
	}
	if _, err = store.Open(ctx, "episode/video.mp4"); err == nil {
		t.Fatal("deleted media still accessible")
	}
}
