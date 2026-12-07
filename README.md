# roomie-backend

Spring Boot 4 / Java 25 API for [Roomie](https://roomie.jannekeipert.de): accounts (email + password,
Google, GitHub), sync of the apartments a user chose to back up, and a caching proxy for IKEA's
product search and 3D models.

Roomie is local-first: the frontend keeps every apartment in IndexedDB and works without an account.
This service only sees apartments whose owner switched sync on.

## Run locally

```sh
docker run -d --name roomie-dev-postgres -e POSTGRES_USER=roomie -e POSTGRES_PASSWORD=roomie \
  -e POSTGRES_DB=roomie -p 5434:5432 postgres:18
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
ROOMIE_DB_PASSWORD=roomie ROOMIE_JWT_SECRET=<32+ random chars> SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run
```

The dev profile listens on **:8090** (8080 is often taken by another local app) and sets plain-HTTP
cookies. Social sign-in appears once `ROOMIE_OAUTH_{GOOGLE,GITHUB}_CLIENT_{ID,SECRET}` are set; the
redirect URI to register is `{ROOMIE_PUBLIC_API_URL}/api/v1/auth/oauth/{provider}/callback`.

IKEA 3D models come from the IKEA 3D model API in namespace `ikea-3d` (`ROOMIE_IKEA_MODEL_API_URL`,
`ROOMIE_IKEA_MODEL_API_TOKEN`). Model sizes are read from each GLB's bounds. Without a token, IKEA
products are placed as stand-in shapes. Locally:

```sh
kubectl -n ikea-3d port-forward svc/ikea-3d-api 18080:8080
ROOMIE_IKEA_MODEL_API_URL=http://127.0.0.1:18080 \
ROOMIE_IKEA_MODEL_API_TOKEN=$(tr -d '\n' < ~/projects/ikea-3d/.secrets/api-token) ...
```

## API

| Path | |
|---|---|
| `POST /api/v1/auth/{register,login,refresh,logout}` | access token in the body, refresh token as httpOnly cookie |
| `GET /api/v1/auth/oauth/{google,github}/authorize` | browser navigation; the callback sets the cookie and redirects into the app |
| `GET/PUT/DELETE /api/v1/apartments/{id}` | whole-document writes guarded by `baseRevision` (409 + `currentRevision` on conflict) |
| `GET /api/v1/ikea/search?q=` · `/ikea/products/{itemNo}` · `/model.glb` | IKEA proxy, open to signed-out users, rate limited per IP |

## Metrics

Micrometer pushes OTLP to the in-cluster Alloy receiver (`ROOMIE_OTLP_METRICS_*`); the OpenTelemetry
Java agent in the image ships traces. Roomie's own meters: `roomie.users.total`, `roomie.users.new.7d`,
`roomie.users.active.1d`, `roomie.apartments.synced`, `roomie.auth.signins{method,outcome}`,
`roomie.sync.writes{outcome}`, `roomie.ikea.requests{kind,outcome}`.
