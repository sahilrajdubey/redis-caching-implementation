# Redis Caching Product API

A Spring Boot REST application that demonstrates Redis-backed caching with Spring Cache, MySQL persistence through Spring Data JPA, and command-line data seeding.

The service exposes a product CRUD API on port `8080`. Redis caches individual product lookups for 10 minutes, while MySQL stores the authoritative product data. Docker Compose provisions both infrastructure services.

## Technology Stack

| Layer | Technology |
| --- | --- |
| Language | Java 25 |
| Application framework | Spring Boot 4.2.0 |
| REST API | Spring Web MVC |
| Persistence | Spring Data JPA / Hibernate |
| Database | MySQL |
| Cache | Redis |
| Cache integration | Spring Cache / Spring Data Redis |
| JSON and date serialization | Jackson |
| Build tool | Maven Wrapper |
| Boilerplate reduction | Lombok |
| Containers | Docker Compose |

## Features

- CRUD operations for products
- Redis cache for `getProductById`
- Cache refresh on product updates
- Cache eviction on product deletion
- 10-minute Redis cache TTL
- MySQL-backed JPA persistence
- Automatic creation of the initial MySQL schema
- Ten sample products seeded on first startup
- String key and JSON value serializers for Redis
- Artificial 500 ms database delay for cache behavior demonstration
- SQL and Spring Cache TRACE logging
- REST error responses for runtime exceptions

## Architecture

### Component Architecture

```mermaid
flowchart LR
    Client[API Client] -->|HTTP / JSON| Controller[ProductController]
    Controller --> Service[ProductService]

    Service -->|Read / Write| Repository[ProductRepository]
    Service -->|Cache annotation| CacheManager[RedisCacheManager]

    Repository -->|JPA / Hibernate| MySQL[(MySQL)]
    CacheManager -->|Lettuce / TCP| Redis[(Redis)]

    Seeder[DataSeeder] -->|On startup| Repository

    subgraph Spring Boot Application
        Controller
        Service
        Repository
        CacheManager
        Seeder
    end
```

### Runtime Architecture

```mermaid
flowchart TB
    subgraph Docker Compose
        M[(MySQL 3306<br/>Database: redis_db)]
        R[(Redis 6379<br/>AOF persistence)]
    end

    A[Spring Boot API<br/>Port 8080] <-->|JDBC| M
    A <-->|Redis protocol| R
    C[HTTP client] <-->|REST API| A
```

### Read-Through Cache Flow

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Service
    participant Redis
    participant MySQL

    Client->>Controller: GET /api/products/{id}
    Controller->>Service: getProductById(id)
    Service->>Redis: Look up products::{id}

    alt Cache hit
        Redis-->>Service: Cached Product
    else Cache miss
        Redis-->>Service: Not found
        Service->>MySQL: findById(id)
        MySQL-->>Service: Product or null
        Service->>Redis: Store Product with 10-minute TTL
    end

    Service-->>Controller: Product
    Controller-->>Client: 200 OK or 404 Not Found
```

### Update and Delete Flow

```mermaid
flowchart TD
    U[PUT /api/products/id] --> US[updateProduct]
    US --> DBU[Load existing product]
    DBU --> SAVE[Save fields to MySQL]
    SAVE --> CP["@CachePut(products, id)"]
    CP --> R1[(Refresh Redis entry)]

    D[DELETE /api/products/id] --> DS[deleteProduct]
    DS --> DEL[Delete product from MySQL]
    DEL --> CE["@CacheEvict(products, id)"]
    CE --> R2[(Remove Redis entry)]
```

## Project Structure

```text
src/main/java/com/redis_demo/redis/
├── RedisApplication.java          # Boot entry point; enables Spring caching
├── config/
│   ├── RedisConfig.java           # Redis cache manager and serializers
│   └── DataSeeder.java            # Seeds ten products at startup
├── controllers/
│   └── ProductController.java     # REST endpoints
├── dto/
│   └── ProductRequestDto.java     # DTO type (not currently used by controller)
├── entity/
│   └── Product.java               # JPA entity and Redis-cached value
├── exceptions/
│   └── GloabalException.java      # RuntimeException handler
├── repositories/
│   └── ProductRepository.java     # JPA repository
└── services/
    └── ProductService.java        # Business logic and cache annotations

src/main/resources/application.yaml # Datasource, Redis, JPA, and server settings
src/test/java/.../RedisApplicationTests.java
docker-compose.yml                 # MySQL and Redis containers
pom.xml                            # Maven dependencies and build plugins
```

## Data Model

The `Product` entity maps to the `product` table.

| Column | Java type | Constraints |
| --- | --- | --- |
| `id` | `Long` | Primary key, auto-generated |
| `name` | `String` | Required |
| `description` | `String` | Maximum length 1000 |
| `price` | `Double` | Required |
| `stock` | `Integer` | Required |
| `category` | `String` | Required |
| `created_at` | `LocalDateTime` | Set automatically before insert |

The entity implements `Serializable` because it is used as a cached value. `@PrePersist` sets `createdAt` with the server's local time.

## Cache Configuration

The Redis cache is named `products`. Its configuration is created in `RedisConfig`:

- Cache key serializer: `StringRedisSerializer`
- Value serializer: Jackson JSON serializer for `Product`
- Default TTL: 10 minutes
- Java time support: `JavaTimeModule`
- Cached key pattern: `products::<id>`

The cache behavior is defined in `ProductService`:

| Operation | Annotation | Effect |
| --- | --- | --- |
| `getProductById(id)` | `@Cacheable` | Reuses a cached product or loads it from MySQL |
| `updateProduct(id, product)` | `@CachePut` | Replaces the cache entry with the updated product |
| `deleteProduct(id)` | `@CacheEvict` | Removes the product cache entry |

The list endpoint is not cached. A create operation does not seed or invalidate a Redis entry because the service has no cache annotation for creation.

## API Reference

Base URL:

```text
http://localhost:8080
```

### Product JSON

```json
{
  "name": "Wireless Mouse",
  "description": "Ergonomic wireless mouse",
  "price": 29.99,
  "stock": 150,
  "category": "Accessories"
}
```

Note: `createdAt` is managed by the entity and should not be supplied by clients.

### Get All Products

```http
GET /api/products
```

Example:

```bash
curl --request GET http://localhost:8080/api/products
```

Response: `200 OK` with a JSON array.

### Get Product by ID

```http
GET /api/products/{id}
```

Example:

```bash
curl --request GET http://localhost:8080/api/products/1
```

Response:

- `200 OK` with the product
- `404 Not Found` when the ID does not exist

### Create Product

```http
POST /api/products
Content-Type: application/json
```

Example request:

```bash
curl --request POST http://localhost:8080/api/products \
  --header "Content-Type: application/json" \
  --data '{
    "name": "Wireless Mouse",
    "description": "Ergonomic wireless mouse",
    "price": 29.99,
    "stock": 150,
    "category": "Accessories"
  }'
```

The controller method does not currently declare `@RequestBody`; it therefore does not reliably bind a JSON request body in its present form. `POST` support should be corrected to use `@RequestBody Product product` before treating the curl example as a working contract.

Response: `200 OK` with the created product when a request can be bound successfully.

### Update Product

```http
PUT /api/products/{id}
Content-Type: application/json
```

Example:

```bash
curl --request PUT http://localhost:8080/api/products/1 \
  --header "Content-Type: application/json" \
  --data '{
    "name": "Updated Mouse",
    "description": "Updated description",
    "price": 34.99,
    "stock": 120,
    "category": "Accessories"
  }'
```

The service copies `name`, `description`, `price`, `stock`, and `category` into the existing entity. The existing `id` and `createdAt` values are preserved.

If the ID is absent, the service returns `null`. The controller does not currently add a `404 Not Found` branch for this response.

### Delete Product

```http
DELETE /api/products/{id}
```

Example:

```bash
curl --request DELETE http://localhost:8080/api/products/1
```

Response: `204 No Content`

## Getting Started

### Prerequisites

- Java 25 or compatible JDK
- Docker and Docker Compose
- Ports `3306`, `6379`, and `8080` available

Docker is recommended for MySQL and Redis. A local Java 25 runtime is still required to run Spring Boot.

### 1. Start Infrastructure

From the project root:

```bash
docker compose up -d
```

This creates:

- A `mysql` container with database `redis_db`
- A `redis` container with Redis Append Only File persistence enabled
- Docker volumes `mysql_data` and `redis_data`

Verify the containers:

```bash
docker compose ps
docker compose logs -f
```

### 2. Run the Application

macOS or Linux:

```bash
./mvnw spring-boot:run
```

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

The application starts at `http://localhost:8080`.

`DataSeeder` runs after application startup. If `product` has no rows, it inserts ten sample records.

### 3. Verify the API

```bash
curl http://localhost:8080/api/products
curl http://localhost:8080/api/products/1
```

The first lookup for an uncached product waits about 500 ms through the artificial delay. Subsequent lookups should be served by Redis and avoid that delay.

### Stop Infrastructure

```bash
docker compose down
```

This stops the containers but preserves the Docker volumes. To remove the containers and volumes:

```bash
docker compose down -v
```

## Configuration

The default configuration is in `src/main/resources/application.yaml`.

```yaml
spring.datasource.url=jdbc:mysql://localhost:3306/redis_db
spring.datasource.username=root
spring.datasource.password=root
spring.data.redis.host=localhost
spring.data.redis.port=6379
server.port=8080
spring.jpa.hibernate.ddl-auto=create-drop
```

### Database Behavior

`spring.jpa.hibernate.ddl-auto=create-drop` recreates the database schema:

- On application startup
- When the application context is closed

Do not use this setting in production. Use migrations and a persistent schema strategy instead.

The MySQL root password and application datasource password are both `root` in the local development setup.

### Cache and Logging

Redis entries expire after 10 minutes. Spring Cache tracing is enabled by:

```yaml
logging.level.org.springframework.cache: TRACE
```

Hibernate SQL is shown in the console through `spring.jpa.show-sql=true`.

## Cache Verification

1. Start MySQL, Redis, and the application.
2. Clear the cache if it contains old values:

   ```bash
   docker exec redis redis-cli FLUSHDB
   ```

3. Call the product endpoint twice:

   ```bash
   curl http://localhost:8080/api/products/1
   curl http://localhost:8080/api/products/1
   ```

4. Inspect Redis:

   ```bash
   docker exec redis redis-cli KEYS "*"
   docker exec redis redis-cli TTL "products::1"
   ```

The cache key must appear after the first uncached lookup. TTL should be approximately 600 seconds after creation.

## Build and Test

Run the test suite:

```bash
./mvnw test
```

Package the application:

```bash
./mvnw clean package
```

Run the packaged JAR:

```bash
java -jar target/redis-0.0.1-SNAPSHOT.jar
```

The Maven build uses Lombok annotation processing and the Spring Boot Maven plugin.

## Implementation Notes and Known Limitations

- The create endpoint's `createProduct(Product product)` parameter should have `@RequestBody`; it is missing in the current controller.
- The update and delete endpoints can return `null` or perform operations for missing IDs without consistent `404` handling.
- `GloabalException` handles `RuntimeException` globally and returns HTTP 500 JSON; it has a misspelled class name.
- `ProductRequestDto` is currently not used. The controller and service operate directly on `Product`.
- `findByCategory` is generated as a derived JPA query but is not exposed by the REST API.
- `createDrop` is destructive and should be replaced for any persistent environment.
- Credentials are development defaults and should be externalized using environment variables or a secret manager.
- Redis cache entries do not cache the all-products result.
- Redis cache deletion is not implemented for create operations.
- The 500 ms `Thread.sleep` is a demonstration aid and should be removed or moved behind a configurable profile in production.
- JPA Open-in-View is enabled by default and may be disabled for a clearer request/database boundary.

## Troubleshooting

### Application cannot connect to MySQL

- Confirm `docker compose ps` shows MySQL as running.
- Confirm port `3306` is not occupied.
- Confirm the database URL is `jdbc:mysql://localhost:3306/redis_db`.

### Application cannot connect to Redis

- Confirm `docker compose ps` shows Redis as running.
- Confirm port `6379` is not occupied.
- Test Redis with:

  ```bash
  docker exec redis redis-cli PING
  ```

### Port 8080 is occupied

Change the application server port:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
```

### Schema or seeded data is missing

Stop the application, recreate the MySQL volume, and restart:

```bash
docker compose down -v
docker compose up -d
./mvnw spring-boot:run
```
