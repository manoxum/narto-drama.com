FROM golang:1.26.9-alpine AS build
WORKDIR /src
COPY services/backend/go.mod services/backend/go.sum ./
RUN go mod download
COPY services/backend/ .
RUN CGO_ENABLED=0 go build -trimpath -o /out/api ./cmd/api && CGO_ENABLED=0 go build -trimpath -o /out/sync ./cmd/sync
FROM alpine:3.23
RUN apk add --no-cache ca-certificates wget && addgroup -S narto && adduser -S -G narto narto
WORKDIR /app
COPY --from=build /out/ /app/
USER narto
EXPOSE 8080
ENTRYPOINT ["/app/api"]
