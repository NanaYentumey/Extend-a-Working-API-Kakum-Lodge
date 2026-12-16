# Kakum Lodge: Cabins API

Kakum Lodge's cabins API, extended for the **Spring Web Fundamentals** applied lab with a
**book-a-cabin feature that stays safe when a guest's app retries**: it refuses overlapping
dates clearly, never creates a second booking for a repeated request, and keeps the full
history of every booking. Every endpoint the front desk already used behaves exactly as before.

## What this is

A layered Spring Boot API (Spring Boot 4.1, JDK 21): controller, service and repository
layers, request and response DTOs with Bean Validation, and one global error handler. It
stores data in memory, so it starts with three cabins and two bookings and resets on restart.

**What's new:**
- Guests book a cabin with `POST /api/cabins/{cabinId}/bookings`, using an `Idempotency-Key`
  header so a retried request is answered from the first one instead of booking twice.
- Every booking change, including the front desk's, is recorded in an append-only history.
- Guests can cancel before check-in day without the booking being erased.

Pricing sits behind one interface, ready for seasonal rates.

## Running it

Needs JDK 21. The Maven Wrapper downloads the right Maven version on first use
(use `mvnw.cmd` in Windows `cmd` or PowerShell).

```bash
./mvnw spring-boot:run   # starts the API on http://localhost:8080
```

The API description is at `http://localhost:8080/swagger-ui.html`. The same description is
committed as [`docs/openapi.json`](docs/openapi.json).

## Running the tests

```bash
./mvnw test              # runs every test and writes target/site/jacoco/index.html
```

What the tests cover, and what they don't, is in [TESTING.md](TESTING.md).

### Try the retry safety

Send the same booking twice with the same key:

```bash
curl -i -X POST http://localhost:8080/api/cabins/1/bookings \
  -H "Content-Type: application/json" -H "Idempotency-Key: try-1" \
  -d '{"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":2,"guestName":"Ama Mensah","phone":"0241234567"}'
```

**First time:** `201 Created` with `Location: .../api/bookings/3` and the price per night.

**Second time:** the same `201`, body and `Location`, plus `Idempotent-Replayed: true`, and
still only one booking at `GET /api/bookings`. Changing the dates but keeping the key gives
`422`. A new key for the same dates gives `409`.

## Endpoints

### Unchanged, used by the front desk

| Method | Path | What it does |
| --- | --- | --- |
| GET | `/api/cabins` | List the cabins |
| GET | `/api/cabins/{id}` | Fetch one cabin |
| POST | `/api/cabins` | Add a cabin |
| PUT | `/api/cabins/{id}` | Change a cabin |
| DELETE | `/api/cabins/{id}` | Remove a cabin |
| GET | `/api/bookings` | List bookings (optional `?cabinId=`) |
| GET | `/api/bookings/{id}` | Fetch one booking |
| POST | `/api/bookings` | Make a booking |
| PUT | `/api/bookings/{id}` | Change a booking |
| DELETE | `/api/bookings/{id}` | Delete a booking (front desk; erases it from the active list) |

Their behaviour is unchanged. The shipped tests and `LegacyContractTest` prove it. Their
OpenAPI description now lists the statuses they really return (for example `201` for
`POST` and `204` for `DELETE`, where the starter's description said `200`).

### New

| Method | Path | What it does | Statuses |
| --- | --- | --- | --- |
| POST | `/api/cabins/{cabinId}/bookings` | A guest books a cabin; requires `Idempotency-Key` | 201, 400, 404, 409, 422 |
| GET | `/api/bookings/{id}/history` | Every recorded event for a booking, even after it is cancelled or deleted | 200, 400, 404 |
| PUT | `/api/bookings/{id}/cancellation` | A guest cancels before check-in day, with a reason | 201, 200, 400, 404, 409 |
| GET | `/api/bookings/{id}/cancellation` | Read a cancellation | 200, 400, 404 |

## Design overview

- **Retry safety:** a guest booking carries an `Idempotency-Key`. A retry with the same key and
  body is answered with the original `201` and changes nothing; a reused key with a different
  request gets `422`.
- **No double-booking:** overlapping nights get `409` whatever the key.
- **One write lock:** every booking change, old and new, takes a single shared lock, so the checks
  and the save cannot interleave with another request.
- **Seasonal pricing:** prices come from a `PricingPolicy` and are returned night by night.
  Seasonal rates are a new policy class, with no change to the API.
- **History:** every booking change is kept in an append-only history with the price that
  applied, so a disputed stay can be reconstructed.

The full reasoning, the alternatives rejected and the limitations are in [DESIGN.md](DESIGN.md).

## Lab deliverables

| Deliverable | Where |
| --- | --- |
| API design note: resource model, URIs, verbs, status codes, what happens when a request arrives twice | [DESIGN.md](DESIGN.md), sections 3 to 5 |
| Design rationale: retry safety, status codes, seasonal pricing | [DESIGN.md](DESIGN.md), sections 5, 8 and 14 |
| Improvement beyond the brief: guest cancellation | [DESIGN.md](DESIGN.md), section 10 |
| Updated OpenAPI description, error shapes included | [`docs/openapi.json`](docs/openapi.json); the starter's is [`docs/openapi-before.json`](docs/openapi-before.json) |
| Tests and test note | `src/test/java` and [TESTING.md](TESTING.md) |
| Shipped tests passing before any change | [`docs/baseline-test-run.txt`](docs/baseline-test-run.txt) |

## Project layout

```text
src/main/java/com/kakum/lodge/
  controller/   HTTP only: paths, headers, status codes, DTOs in and out
  service/      every business rule: overlap, capacity, retry safety, pricing, history
  repository/   in-memory storage, no rules
  model/        entities and value objects (StayPeriod, PriceQuote, IdempotencyKey, ...)
  dto/          request and response records with Bean Validation
  exception/    one exception per thing that can go wrong
  web/          GlobalExceptionHandler (errors in one ApiError shape), @GuestEndpoint,
                and the Idempotency-Key header names
  config/       the Clock, in the lodge's time zone (Africa/Accra)
```

## Licence

The changes made in this repository after the starter (commit `9d2d671`) are released under
the [MIT licence](LICENSE). The starter code was provided by AmaliTech for the lab and remains
under its authors' terms.
