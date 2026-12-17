# Test note

What the tests prove about the book-a-cabin feature, and what they don't.

## Running them

```bash
./mvnw test
```

This runs every test and writes a coverage report to `target/site/jacoco/index.html`.

**Latest run:** 128 tests, all passing. JaCoCo measured **99.6% of lines (466/468)** and **100% of branches (90/90)** across the application code. The two uncovered lines are the starter's `LodgeApiApplication.main`, which tests never call.

The 14 tests that shipped with the starter (`BookingApiTest`, `CabinApiTest`) are unmodified and still pass. Their output on the untouched starter is in [`docs/baseline-test-run.txt`](docs/baseline-test-run.txt).

## What is covered

| Area | Test class | What it shows |
| --- | --- | --- |
| Existing endpoints unchanged | `BookingApiTest`, `CabinApiTest` (shipped), `LegacyContractTest` | The shipped contract still holds. `LegacyContractTest` passes against the untouched starter as well as now (its first tests were written before any feature code), and pins behaviour the shipped tests leave open: overlapping dates still accepted by `POST` and `PUT /api/bookings`, malformed JSON still getting Spring Boot's default `400` rather than the API's error shape, a stay of any length still accepted by `POST`, an id that isn't a number still getting Spring Boot's default `400`, unknown ids on `PUT` and `DELETE`, fetching one cabin, and deleting a cabin that has bookings. |
| Book a cabin: happy path | `CabinBookingApiTest` | `201`, `Location: /api/bookings/{id}`, three nightly charges and their total, the booking visible to the front desk at `GET /api/bookings/{id}`, check-in today accepted, and back-to-back stays accepted. |
| **Retry safety** | `CabinBookingApiTest` | The same key and body sent twice gives the same `201`, body and `Location`, plus `Idempotent-Replayed: true`. Afterwards `GET /api/bookings` shows exactly one new booking, and the history has exactly one `CREATED` event carrying the key. A failed attempt does not use up its key. |
| **Retry safety under concurrency** | `CabinBookingConcurrencyTest` | 8 identical requests released at the same instant create one booking, and all 8 get its id. 8 requests with different keys for the same nights create one booking, and the other 7 get `409`. |
| Error paths | `CabinBookingApiTest` | **422:** the key reused with a different body, or for another cabin. **409:** overlapping dates (and the message never names the other guest), or a new key for nights already booked. **404:** unknown cabin. **400 with field detail:** missing, blank or over-long key; each missing or invalid field; check-out not after check-in; check-out missing; more guests than the cabin sleeps; check-in before today; a stay longer than 30 nights (30 is accepted), including one so long its night count would overflow an int; an impossible date; a number given as text or too large for its field; a missing body; a body that isn't JSON; a cabin id that isn't a number. The cancellation and history endpoints also name a booking id that isn't a number. |
| History | `BookingHistoryApiTest`, `BookingHistoryServiceTest` | Front-desk create, change and delete are all recorded, and the history survives the delete. A seed booking's history starts at its first change, and an unknown id gives `404`. When rates change, a booking keeps its agreed price if only the guest's details change; it is repriced when the dates change; a deletion keeps the agreed price; and the price is omitted if the cabin no longer exists, or for a front-desk stay longer than a year (a year exactly is still priced). |
| Cancellation (improvement) | `CancellationApiTest` | `201` with `Location`; the booking leaves the active list and its nights can be booked again; the `CANCELLED` event keeps the reason and price. An identical repeat returns `200` and records nothing. A different reason gives `409`, and so does a stay that has started. An unknown or deleted booking gives `404`, a blank reason or invalid body gives `400`, and the cancellation can be read back. A retried booking after a cancellation replays the original `201` without bringing the booking back. |
| Cancellation under concurrency | `CancellationConcurrencyTest`, `BookingWriteLockTest` | 8 identical cancellations released at the same instant cancel once: one cancellation, seven repeats, and one `CANCELLED` event. A front-desk change that has read a booking and is about to save it cannot save it back after a guest cancels it; the test holds the save open, so it forces that exact interleaving every run. |
| Seasonal pricing readiness | `SeasonalPricingReadinessTest` | With a different `PricingPolicy` registered (weekend nights at 1000.00), the unchanged endpoint returns per-night rates of 1000, 1000 and 650 in the same response shape. |
| Domain rules | `StayPeriodTest`, `IdempotencyKeyTest`, `FlatNightlyRatePricingTest` | Every overlap case (identical, inside, around, partial, back-to-back on either side, separate), the night count, invalid date ranges, the key length limits, and flat pricing. |
| API description | `OpenApiContractTest` | Every operation documents exactly the statuses it returns. `Idempotency-Key` is a required header. The error shape is documented. `docs/openapi.json` matches what the application serves, so the published description cannot drift from the code. |

**Checking that the concurrency tests can fail:** each one was run three times with the lock it guards against removed.
- `CabinBookingConcurrencyTest`, with the booking lock removed: it failed every time, because duplicate bookings were created.
- `CancellationConcurrencyTest`, with the cancellation lock removed: it failed every time.
- `BookingWriteLockTest`, with the front desk given a separate lock: it failed every time, because the cancelled booking came back.

With the shared lock, all three pass. So each test detects the race it is meant to catch.

**Repeatability:** "today" is fixed at 10 December 2026 by `FixedClockConfiguration`, so date rules, event times and error timestamps give the same results whenever the tests run.

## What is not covered

- **Restarts and durability.** Everything is in memory, as in the starter, so nothing checks that bookings, history or keys survive a restart, because they don't.
- **More than one running instance.** The lock only works within one JVM. Two instances behind a load balancer could each accept the same retry. [DESIGN.md](DESIGN.md#13-limitations) describes the database constraints that would replace the lock. They are not built, so they are not tested.
- **The concurrency tests are evidence, not proof.** They show that overlapping requests are serialised in practice and that removing the lock breaks them. They can't prove that no interleaving anywhere can go wrong.
- **The legacy endpoints still don't check overlaps.** `POST` and `PUT /api/bookings` take the shared `BookingWriteLock`, so they can no longer interleave with a guest booking or cancellation. But they still don't check overlaps, so a front-desk change can double-book a guest booking. That is the existing behaviour, kept on purpose and pinned by `LegacyContractTest`.
- **Security and load.** The API has no authentication, so there are no access-control tests, and there are no performance or load tests.
- **Swagger UI.** The rendered page was checked by hand, not by a test. The description behind it is tested by `OpenApiContractTest`.
- **Uncovered code:** only the starter's `LodgeApiApplication.main`. The defensive `IllegalStateException` in `CabinBookingService.replay`, which can only happen if the stores are corrupt, is covered by `CabinBookingServiceTest`, which builds that corrupt state on purpose.
