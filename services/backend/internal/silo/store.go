package silo

import (
	"context"
	"github.com/minio/minio-go/v7"
	"github.com/minio/minio-go/v7/pkg/credentials"
	"io"
	"narto.studio/backend/internal/archive"
	"strings"
)

type Store struct {
	Client *minio.Client
	Bucket string
}

func Open(ctx context.Context, endpoint, user, password, bucket string, secure bool) (*Store, error) {
	client, err := minio.New(endpoint, &minio.Options{Creds: credentials.NewStaticV4(user, password, ""), Secure: secure})
	if err != nil {
		return nil, err
	}
	s := &Store{client, bucket}
	exists, err := client.BucketExists(ctx, bucket)
	if err != nil {
		return nil, err
	}
	if !exists {
		if err = client.MakeBucket(ctx, bucket, minio.MakeBucketOptions{}); err != nil {
			return nil, err
		}
	}
	return s, nil
}
func (s *Store) Put(ctx context.Context, key string, reader io.Reader, size int64, mime string) error {
	_, err := s.Client.PutObject(ctx, s.Bucket, key, reader, size, minio.PutObjectOptions{ContentType: mime})
	return err
}
func (s *Store) Open(ctx context.Context, key string) (archive.Reader, error) {
	object, err := s.Client.GetObject(ctx, s.Bucket, key, minio.GetObjectOptions{})
	if err != nil {
		return nil, err
	}
	if _, err = object.Stat(); err != nil {
		object.Close()
		return nil, err
	}
	return object, nil
}
func (s *Store) Delete(ctx context.Context, prefix string) error {
	if !strings.HasSuffix(prefix, "/") {
		return archive.ErrMissing
	}
	for object := range s.Client.ListObjects(ctx, s.Bucket, minio.ListObjectsOptions{Prefix: prefix, Recursive: true}) {
		if object.Err != nil {
			return object.Err
		}
		if err := s.Client.RemoveObject(ctx, s.Bucket, object.Key, minio.RemoveObjectOptions{}); err != nil {
			return err
		}
	}
	return nil
}
