# inventory-grpc

A small inventory service with a gRPC API. The repository is both:

- an **application**: `com.shadowman.inventory.server.InventoryServer` serves stock checks,
  reservations and releases from an in-memory store seeded with a few SKUs;
- a **library**: `com.shadowman.inventory.client.InventoryClient` (plus `Reservation` and
  `InventoryUnavailableException`) is the Java client other services compile against.

Maven coordinates: `com.shadowman:inventory-grpc:1.0.0-SNAPSHOT`.

## Place among the three repositories

| Repository | App | Relationship |
|---|---|---|
| [external-deps-repo-1](https://github.com/ai-shadowman/external-deps-repo-1) (this one) | `inventory-grpc`, Java 8 | defines `inventory.proto` and the client library |
| [single-repository-tester-has-external-deps](https://github.com/ai-shadowman/single-repository-tester-has-external-deps) | `orders-service`, Java 11 / Spring Boot | includes this repo as a git submodule at `libs/inventory-grpc` and calls it through `InventoryClient` |
| [external-deps-repo-2](https://github.com/ai-shadowman/external-deps-repo-2) | `shipping-notifier`, Python 3.7 | consumes `orders-service` events from RabbitMQ; no link to this repo |

## Layout

| Package | Contents |
|---|---|
| `src/main/proto/inventory.proto` | service `shadowman.inventory.v1.InventoryService`, Java classes generated into `com.shadowman.inventory.proto` |
| `com.shadowman.inventory.client` | `InventoryClient`, `InventoryUnavailableException` |
| `com.shadowman.inventory.model` | `Reservation` |
| `com.shadowman.inventory.server` | `InventoryServer` (main), `InventoryServiceImpl`, `StockRepository`, `InMemoryStockRepository`, `ServerConfig` |

## Behaviour

- `CheckStock`: an unknown SKU has 0 available.
- `ReserveStock`: a blank SKU or a quantity below 1 fails with `INVALID_ARGUMENT`; asking for more
  than is available returns `reserved=false` with a reason.
- `ReleaseStock`: an unknown or already released reservation returns `released=false`.
- `InventoryClient` uses TLS unless built with `plaintext=true`, puts its deadline on every call,
  and turns `UNAVAILABLE` and `DEADLINE_EXCEEDED` into `InventoryUnavailableException`. Other gRPC
  errors propagate as `StatusRuntimeException`.

Server environment variables: `INVENTORY_PORT` (default 9090); `INVENTORY_TLS_CERT` and
`INVENTORY_TLS_KEY` (PEM files) enable TLS, otherwise the server listens in plaintext.

## Build

Builds are run in a container (podman or docker):

```sh
podman run --rm -v "$PWD":/w -v augur-fixtures-m2:/root/.m2 -w /w \
  maven:3.8-eclipse-temurin-8 mvn -B verify
```

A native build on Apple Silicon macOS fails: `protoc` 3.12.0 and `protoc-gen-grpc-java` 1.30.2
publish no `osx-aarch_64` binaries. The linux-aarch_64 and linux-x86_64 binaries work, hence the
container. Maven 4 images cannot run JDK 8; use Maven 3.8.

## Pinned versions

All versions are deliberately dated and pinned exactly:

| Component | Version |
|---|---|
| Java (source/target) | 1.8 |
| grpc-java (`grpc-netty-shaded`, `grpc-protobuf`, `grpc-stub`, `grpc-testing`) | 1.30.2 |
| protobuf-java / protoc | 3.12.0 |
| protoc-gen-grpc-java | 1.30.2 |
| protobuf-maven-plugin | 0.6.1 |
| os-maven-plugin | 1.6.2 |
| javax.annotation-api | 1.3.2 |
| slf4j-api | 1.7.25 |
| JUnit | 4.12 |
| maven-compiler-plugin | 3.8.1 |
| maven-surefire-plugin | 2.22.2 |

No version had to be changed from the starting set to make the build pass.
