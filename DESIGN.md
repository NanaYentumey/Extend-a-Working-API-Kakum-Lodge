# Design: book-a-cabin for Kakum Lodge

## The new feature at a glance

| Verb | URI | What it does | Status codes |
| --- | --- | --- | --- |
| `POST` | `/api/cabins/{cabinId}/bookings` | A guest books a cabin for a date range. Requires the `Idempotency-Key` header. | `201` created, with `Location: /api/bookings/{id}` · `201` replayed for a retry (same body and `Location`, plus `Idempotent-Replayed: true`) · `400` invalid input, with field-level detail · `404` unknown cabin · `409` the dates overlap an active booking · `422` the key was already used for a different request |
| `GET` | `/api/bookings/{id}/history` | Every recorded event for a booking, oldest first, so a disputed stay can be reconstructed. It still works after the booking is cancelled or deleted. | `200` (an empty list for a seed booking that hasn't changed yet) · `400` the id is not a number · `404` the id is neither an active booking nor in the history |
| `PUT` | `/api/bookings/{id}/cancellation` | **Improvement beyond the brief:** a guest cancels with a reason. The booking leaves the active list and its dates are freed; its history is kept. | `201` cancelled now · `200` the identical cancellation was already recorded (a retry) · `400` invalid input · `404` no active or cancelled booking with that id · `409` the stay has already started, or the booking was already cancelled with a different reason |
| `GET` | `/api/bookings/{id}/cancellation` | Read a booking's cancellation. | `200` · `400` the id is not a number · `404` the booking is not cancelled |

**When the same create arrives twice, only one booking exists afterwards.** The first request creates it (`201`). A retry with the same `Idempotency-Key` and the same body writes nothing and receives the original `201` again. The details are in [section 4](#4-sending-the-same-request-twice).

Every existing endpoint (`/api/cabins/**`, `/api/bookings` and `/api/bookings/{id}`) keeps its exact current behaviour.

## Contents

- [The new feature at a glance](#the-new-feature-at-a-glance)
- [1. The problem this solves](#1-the-problem-this-solves)
- [2. Design rules](#2-design-rules)
- [3. Resource model](#3-resource-model)
  - [Request and response shapes](#request-and-response-shapes)
- [4. Sending the same request twice](#4-sending-the-same-request-twice)
- [5. Why these status codes](#5-why-these-status-codes)
- [6. Business rules](#6-business-rules)
- [7. What each layer knows](#7-what-each-layer-knows)
- [8. Ready for seasonal pricing](#8-ready-for-seasonal-pricing)
- [9. History that is never lost](#9-history-that-is-never-lost)
- [10. Improvement beyond the brief: guest cancellation](#10-improvement-beyond-the-brief-guest-cancellation)
- [11. What stays exactly as it is](#11-what-stays-exactly-as-it-is)
- [12. Alternatives considered](#12-alternatives-considered)
- [13. Limitations](#13-limitations)
- [14. Design rationale in brief](#14-design-rationale-in-brief)
- [15. Tracing one request through the layers](#15-tracing-one-request-through-the-layers)

---

## 1. The problem this solves

Kakum Lodge's front desk already lists cabins and manages bookings through this API. Two things go wrong when guests book from their app:

- **Duplicates on retry.** When the network is slow, the app retries the request, and the lodge sometimes ends up with two bookings for one stay.
- **No clean refusal.** When a cabin is already booked for overlapping dates, the API doesn't say so clearly.

The manager wants a book-a-cabin feature that refuses overlapping dates clearly, never creates a second booking for a repeated request, and keeps history, so a disputed stay can always be reconstructed. Seasonal pricing is coming next and must not force a redesign.

## 2. Design rules

1. **Leave every existing endpoint alone.**
   - The front desk depends on `/api/cabins/**` and `/api/bookings/**` as they behave today.
   - Adding the overlap rule to `POST /api/bookings` would change what that endpoint does: a request that gets `201` today would start getting `409`. So the feature uses new URIs.
   - The shipped tests, plus new characterization tests, prove the old behaviour is unchanged.
2. **One booking, one identity.**
   - A booking made by a guest goes into the same store as every other booking. The front desk sees it in `GET /api/bookings`, and its canonical URI is `/api/bookings/{id}`, which is where `Location` points.
   - There is no second "reservation" concept. The lodge has one word for this thing, so the API does too.
3. **Business rules live in the service layer.**
   - Overlap, capacity, dates, retry safety, pricing, history and locking all live there.
   - Controllers only translate HTTP to and from DTOs. Repositories only store and find.
   - Entities never cross the controller boundary.

## 3. Resource model

- **Cabin** (existing): `id`, `name`, `sleeps`, `nightlyRate`.
- **Booking** (existing): `id`, `cabinId`, `checkIn`, `checkOut`, `guests`, `guestName`, `phone`. It is held in the active-bookings store that the front desk reads.
- **Booking event** (new, append-only): one record per thing that happened to a booking.
  - Types: `CREATED`, `CHANGED`, `CANCELLED`, `DELETED`.
  - Each event carries the time, a full snapshot of the booking, the price that applied, the idempotency key (for guest bookings) and the reason (for cancellations).
  - Events are never updated or removed. The history of a booking is its events in the order they were recorded.
- **Idempotency record** (new): the key, the request it was first used with, and the id of the booking it created.
- **Cancellation** (new): a view over the `CANCELLED` event (reason and time).
- **Stay period** (new value object): `checkIn` and `checkOut`, treated as the nights from `checkIn` up to but not including `checkOut`.
- **Price quote** (new value object): one charge per night (date and rate) and the total.

### Request and response shapes

`POST /api/cabins/1/bookings` with the header `Idempotency-Key: 6f1d2c1e-7b0a-4a39-9a51-3c2b8f0e4d11`:

```json
{
  "checkIn": "2027-01-08",
  "checkOut": "2027-01-11",
  "guests": 2,
  "guestName": "Ama Mensah",
  "phone": "0241234567"
}
```

`201 Created`, with `Location: http://localhost:8080/api/bookings/3`:

```json
{
  "id": 3,
  "cabinId": 1,
  "checkIn": "2027-01-08",
  "checkOut": "2027-01-11",
  "nights": 3,
  "guests": 2,
  "guestName": "Ama Mensah",
  "phone": "0241234567",
  "price": {
    "nightlyCharges": [
      { "date": "2027-01-08", "rate": 650.00 },
      { "date": "2027-01-09", "rate": 650.00 },
      { "date": "2027-01-10", "rate": 650.00 }
    ],
    "total": 1950.00
  },
  "bookedAt": "2026-12-16T14:05:00Z"
}
```

Every error uses the starter's existing error shape, from `GlobalExceptionHandler.ApiError`. The handler is extended, not duplicated:

```json
{
  "timestamp": "2026-12-16T14:05:00Z",
  "status": 409,
  "error": "Conflict",
  "message": "Cabin 2 is already booked from 2026-12-20 to 2026-12-23",
  "fields": {}
}
```

For invalid input, `fields` names each bad field. Examples are `{"checkOut": "must be after checkIn"}`, `{"guests": "Cabin 1 sleeps at most 2"}` and `{"Idempotency-Key": "must not be blank"}`.

A `409` never reveals who holds the clashing booking. It gives only the dates.

## 4. Sending the same request twice

The create runs as one unit under `BookingWriteLock`, the lock every booking change takes (guest bookings, cancellations, and front-desk creates, changes and deletes): look up the key → validate → check for overlaps → save the booking → append the `CREATED` event → store the key record. No other create can interleave with these steps.

| Situation | What the service does | Response | State afterwards |
| --- | --- | --- | --- |
| **First request** with key K and body B | There is no record for K. The input is valid and nothing overlaps, so it saves booking N, appends `CREATED` (snapshot and price) and stores {K, B, N}. | `201`, `Location: /api/bookings/N` | 1 booking, 1 event, 1 key record |
| **The same request again** (K and B) | It finds K and the stored request equals B. **It writes nothing.** It rebuilds the original response from the `CREATED` event. | `201`, same body, same `Location`, plus `Idempotent-Replayed: true` | Unchanged: still 1 booking, 1 event, 1 key record |
| **Same key, different request** (K with B′, or K on another cabin) | It finds K but the stored request differs. It writes nothing. | `422` | Unchanged |
| **Two copies arrive at the same moment** | The lock makes them run one after the other. The second finds K already recorded. | Both get `201`; the second is a replay | 1 booking |
| **New key, same dates** (the app lost its key, or a different guest) | No record for the key. The overlap check finds booking N. | `409` | Unchanged |
| **First attempt failed** (`400`, `404` or `409`) | No key record is stored for a failed attempt. | A retry is evaluated afresh | Nothing was created |

Two independent things therefore protect against duplicates: the key makes a retry safe, and the overlap rule means a second booking for the same dates can never be created, whatever the key.

**About the key:**
- **Format:** the client generates it, one per booking attempt (a UUID is recommended), and reuses it only when retrying that attempt. It is an opaque string of 1 to 255 characters.
- **Scope:** keys are matched across the whole API, because the API has no client accounts to scope them to.
- **Lifetime:** a key is kept as long as the booking's history, which costs little and links each booking to the request that made it.
- **Replay after a cancellation:** a replay still returns the original `201`, because it reports the outcome of that request, not the booking's current state.

## 5. Why these status codes

- **`201 Created` + `Location`:** a new booking resource was created. `Location` gives its canonical URI, so the client can fetch it with the existing `GET /api/bookings/{id}`.
- **`201` again on a retry, not `200`:** the client that retries never saw the first response. Replaying it gives that client exactly the answer it missed, so the app needs one success path, not two. This is the behaviour described by the IETF `Idempotency-Key` draft and used by payment APIs such as Stripe. `Idempotent-Replayed: true` lets anyone who cares tell a replay from a fresh create.
- **`400 Bad Request`:** the request is wrong on its own terms, and the client must change it before trying again. This covers:
  - missing or invalid fields;
  - a check-out that isn't after check-in, a check-in in the past, or a stay longer than 30 nights;
  - more guests than the cabin sleeps;
  - a missing, blank or over-long key (more than 255 characters);
  - an unreadable date, or an id in the path that is not a number.

  The starter already uses `400` for its business validation (check-out after check-in), so this stays consistent. `fields` says exactly what to fix.
- **`404 Not Found`:** the cabin in the path doesn't exist. Because the cabin is part of the URI, `404` is unambiguous: `/api/cabins/99/bookings` names a collection under a cabin that isn't there.
- **`409 Conflict`:** the request is valid, but it clashes with the current state of the lodge (the dates are taken, or the stay has already started). The same request could succeed later if the state changes, for example after a cancellation.
- **`422 Unprocessable Content`:** the key was reused with a different request. This is the client misusing the key, not a clash over dates, so it gets its own code. The IETF `Idempotency-Key` draft (draft-ietf-httpapi-idempotency-key-header-08) uses `422` for exactly this case. Keeping it separate from `409` lets the app tell "pick other dates" apart from "you have a bug in how you generate keys".
- **The cancellation `PUT`: `201` the first time, `200` for a repeat.** HTTP requires `201` when a `PUT` creates the resource; a repeat finds the state already as requested, so it returns `200`. `PUT` is idempotent by definition, so this endpoint needs no key.

## 6. Business rules

- **Overlap.** Two stays overlap when each starts before the other ends: `a.checkIn < b.checkOut && b.checkIn < a.checkOut`. Checking out on the day the next guest checks in is allowed. Every active booking for the cabin counts, including those made at the front desk.
- **Dates.** `checkOut` must be after `checkIn`. `checkIn` may be today or later, where "today" is taken in the lodge's time zone (`Africa/Accra`) from an injected `Clock`, so tests are repeatable.
- **Length.** A guest can book at most 30 nights; a longer stay gets `400` on `checkOut` and is arranged with the front desk. The limit is an assumption to confirm with the manager. It also bounds the size of every quote, response and history event, because a quote holds one charge per night.
- **Capacity.** `guests` must be between 1 and the cabin's `sleeps`.
- **Price.** The server always calculates the price; the client never sends it.

## 7. What each layer knows

| Layer | Knows | Does not know |
| --- | --- | --- |
| Controller (`CabinBookingController`, `CancellationController`, `BookingHistoryController`) | HTTP: paths, headers, status codes, `Location`, request and response DTOs | Business rules, storage, entities |
| Service (`CabinBookingService`, `BookingRules`, `CancellationService`, `BookingHistoryService`, `BookingService`, `PricingPolicy`, `BookingResponseMapper`) | Every rule: overlap, capacity, dates, retry safety, pricing, history, locking. `BookingResponseMapper` turns entities into DTOs before they leave the layer. | HTTP |
| Repository (`BookingRepository`, `CabinRepository`, `BookingHistoryRepository`, `IdempotencyKeyRepository`) | How to store and find records | Any rule |

Dependencies are injected through constructors, exactly as the starter does.

## 8. Ready for seasonal pricing

The lodge will soon charge a nightly rate that depends on the dates. The design takes that on without a rewrite:

- **Pricing is behind an interface.** `PricingPolicy.quote(cabin, stayPeriod)` returns a `PriceQuote`. Today's `FlatNightlyRatePricing` charges `cabin.nightlyRate` for every night. Seasonal pricing becomes a new class (for example `SeasonalPricing`) registered in its place. The booking service, controllers, URIs and DTOs don't change.
- **The response is already per night.** Clients already receive `nightlyCharges`, one rate per night. When rates start to differ, clients get different numbers in the same shape, so it isn't a breaking change and needs no new API version.
- **Every booking keeps the price it was given.** The quote is stored with each history event. When seasonal rates are introduced or changed, existing bookings keep their agreed price, and a dispute about what a guest was charged can be answered from the history.

## 9. History that is never lost

- **All bookings are covered, including the front desk's.** The existing `BookingService` create, update and delete each append one event. This adds one line per method and doesn't change their responses. A booking removed with `DELETE /api/bookings/{id}` therefore still has its full history.
- **The history repository can only append and read.** It has no update or delete method, so no code path can rewrite the past.
- **A guest cancellation records why and when.** It removes the booking from the active list, so the dates become free and the front desk no longer sees it, and appends a `CANCELLED` event with the reason and time. `GET /api/bookings/{id}` then returns `404`, exactly as it does after a delete today.
- **A front-desk change keeps the agreed price.** A change to a guest's name or phone through `PUT /api/bookings/{id}` keeps the original price. A new quote is calculated only when the cabin or dates change.
- **Very long front-desk stays are recorded without a price.** The existing endpoints accept a stay of any length and must keep doing so. Pricing a stay to the year 9999 night by night would keep millions of charges for one booking, so a stay longer than a year (366 nights) is recorded with its full snapshot but no price.

## 10. Improvement beyond the brief: guest cancellation

**What it adds.** Guests can cancel their own booking (`PUT /api/bookings/{id}/cancellation` with a reason), and anyone can read the cancellation back.

**Why it matters to the lodge:**
- **Freed dates can be sold again.** Today a guest who changes plans has to phone the front desk, and if they don't, the cabin stays blocked.
- **Less work for the front desk.** Guests handle their own changes of plan.
- **Disputes can be settled.** Every cancellation keeps who it was, when and why, and the original booking and price stay in the history. Today the only option is `DELETE`, which erases the booking.
- **It is safe on a bad connection.** `PUT` makes a retried cancellation harmless, which matches the brief's concern with unreliable networks.

**Rules:**
- A stay can be cancelled only before its check-in date. On or after that day it returns `409`, because changing a stay in progress is a front-desk decision.
- Repeating the same cancellation returns `200`. Repeating it with a different reason returns `409`, because a cancellation is a record and is not rewritten.

## 11. What stays exactly as it is

- **Every existing endpoint keeps its status codes, request bodies and response bodies.** That is all of `/api/cabins/**`, plus `/api/bookings` and `/api/bookings/{id}`. The shipped `BookingApiTest` and `CabinApiTest` stay unmodified and green.
- **Characterization tests pin current behaviour the shipped tests don't cover:**
  - `POST` and `PUT /api/bookings` still accept overlapping dates;
  - malformed JSON, or an impossible date, still gets Spring Boot's default `400`;
  - an unknown id on `PUT` or `DELETE /api/bookings/{id}` still returns `404`;
  - deleting a cabin still leaves its bookings in place.
- **The legacy `POST` and `PUT` still don't check overlaps.** A front-desk change can therefore still double-book. That is today's behaviour, and changing it would break the contract the front desk relies on. Guests should use the new endpoint.
- **The error handler is extended with new mappings, never changed.** Errors only the new endpoints can raise, such as a malformed body on a new endpoint, are mapped to the existing error shape. The existing endpoints' errors don't change.

**OpenAPI:**
- The starter's generated description lists only `200` responses. It shows `POST` as `200` although it returns `201`, `DELETE` as `200` although it returns `204`, and no errors at all (see `docs/openapi-before.json`).
- The new endpoints are documented with every status code, the error shape with examples, the `Idempotency-Key` header and the `Location` and `Idempotent-Replayed` response headers.
- Correcting the existing endpoints' documentation to match what they actually do is a documentation-only change: their behaviour stays the same.

**Renaming a request field is a breaking change, so it needs care.** Suppose `checkIn` in the request were renamed to `arrivalDate`:
- clients still sending `checkIn` would get `400`, with `arrivalDate` reported as missing;
- the OpenAPI description and the tests would have to change;
- the service mapping would stop compiling until it was updated.

The `Booking` entity, the repositories and the stored history would be untouched, because the DTO keeps them apart from the wire format. A rename like this needs either a new version or a transition period that accepts both names.

## 12. Alternatives considered

- **Adding overlap checks and keys to `POST /api/bookings`.** Rejected: it changes the behaviour of an endpoint the front desk relies on.
- **A versioned `/api/v2/bookings`.** Rejected: versions are for breaking changes, and adding new endpoints is not a breaking change.
- **`PUT /api/bookings/{clientGeneratedId}` instead of a key.**
  - In its favour: `PUT` is naturally idempotent.
  - Against it: the client would choose the booking's id, and `PUT` means "create or replace". A second `PUT` with different dates would then have to mean "move my booking", which is a different feature with different rules.
  - A key on `POST` keeps "create" and "change" separate.
- **Matching duplicates on the request content, with no key.** Rejected: a slightly different retry (for example, a corrected phone number) would be refused as a conflict with the guest's own booking, and the client would have no way to know whether its first attempt succeeded.
- **Returning `200` instead of `201` on a replay.** Rejected: the client would need two success paths for one outcome (see section 5).

## 13. Limitations

- **Storage is in memory, as in the starter.** Bookings, history and keys are lost when the application restarts. Each store sits behind its own repository class, so moving to a database changes only that class.
- **The lock works within one running instance.** With several instances, or a database, the same guarantees come from a unique constraint on the idempotency key and an exclusion constraint on (cabin, date range), inside one transaction.
- **Keys don't expire.** A production system would keep them for a fixed window (for example 24 hours, as payment APIs do) and keep the link from booking to key in the history.
- **Seed bookings have no history before startup.** The two sample bookings are created directly in the repository when the application starts, so their history begins with their first change.
- **There is no authentication anywhere in the API,** so anyone who knows a booking id can cancel it, just as anyone can delete one today. Guest identity is outside this lab's scope.

What the tests do and don't prove is in [TESTING.md](TESTING.md).

## 14. Design rationale in brief

**Why an idempotency key keeps the create safe.**
- **A retry is told apart by the client's key.** The client names each booking attempt with a key and reuses it only when retrying that attempt. The server can then tell "the same request again" (replay the answer, change nothing) from "a new request" (book, or refuse with `409`). Neither the client's timing nor the request's content has to be guessed.
- **The alternatives were weaker** (section 12). A client-chosen id with `PUT` would mix "create" with "replace". Matching on the request body would turn a corrected retry into a conflict with the guest's own booking.
- **The overlap rule is a second line of defence.** A client that loses its key still can't double-book.
- **A lock makes the checks and the save one step.** That is what makes it hold when copies arrive at the same moment, not just one after another.

**Why these status codes.**
- `201` with `Location` for a new booking, and the same `201` replayed for a retry, so the client has one success path.
- `400` for input the client must fix, with `fields` saying exactly what.
- `404` for a cabin that isn't there.
- `409` for valid requests that clash with the lodge's current state.
- `422` for a key reused with a different request, separate from `409` so the app can tell "pick other dates" from "fix how you generate keys".
- Section 5 gives the full reasoning.

**How seasonal pricing fits without a rewrite.**
- **Pricing sits behind `PricingPolicy`,** so seasonal rates are a new class registered in place of `FlatNightlyRatePricing`. The booking code, URIs and DTOs don't change.
- **The response already lists one rate per night,** so clients see different numbers in the same shape. Under the usual API-evolution rules that is not a breaking change and needs no new version.
- **Each booking's history stores the price it was given,** so introducing or changing rates never reprices an existing booking.
- **`SeasonalPricingReadinessTest` shows it working:** it registers a stand-in weekend policy and the unchanged endpoint returns the new rates.

**Why guest cancellation is the improvement.** It turns a phone call and a hard `DELETE`, which erases the booking, into a self-service action that:
- frees the nights for sale again;
- keeps the reason, time and price for disputes;
- is safe to retry on a bad connection, because `PUT` is idempotent.

It builds on the history the manager asked for, rather than adding something cosmetic.

## 15. Tracing one request through the layers

`POST /api/cabins/1/bookings` with `Idempotency-Key: K` and a valid body for 8 to 11 January 2027.

| Step | Class | What happens | What this layer knows |
| --- | --- | --- | --- |
| 1 | `CabinBookingController.book` | Spring binds the path, the header and the body, and Bean Validation checks `CabinBookingRequest` (including `@CheckOutAfterCheckIn`). Invalid input stops here with `400`. | HTTP only |
| 2 | `CabinBookingService.book` | Wraps the header in `IdempotencyKey` (blank or too long gives `400`) and the body in a `BookingIntent`. Takes `BookingWriteLock`. | Rules, no HTTP |
| 3 | `IdempotencyKeyRepository.findByKey` | **First time:** nothing found. **Retry:** finds {K, intent, booking 3}. | Storage only |
| 4a | `CabinBookingService.replay` (retry) | The intents are equal, so it reads the `CREATED` event from `BookingHistoryService.findCreated`, and `BookingResponseMapper.toConfirmation` rebuilds the original confirmation from it. **Nothing is written.** A different intent gives `422`. | Rules |
| 4b | `BookingRules.cabinToBook` (first time) | Finds the cabin (`404` if missing), checks the stay starts today or later and lasts at most 30 nights and that the guests fit (`400`), and checks for overlaps against `BookingRepository.findByCabinId` (`409`). | Rules |
| 4c | `CabinBookingService.createBooking` (first time) | Prices the stay with `PricingPolicy.quote`, saves with `BookingRepository.save`, appends `CREATED` with `BookingHistoryService.recordGuestBooking`, and stores {K, intent, id} with `IdempotencyKeyRepository.save`. The confirmation is built from the `CREATED` event, exactly as a replay builds it. | Rules |
| 5 | `CabinBookingService.book` | Releases the lock and returns a `BookingOutcome` (a DTO plus a replayed flag). No entity leaves the service. | Rules |
| 6 | `CabinBookingController.book` | Builds `Location: /api/bookings/3` and returns `201`, adding `Idempotent-Replayed: true` on a replay. | HTTP only |
| Errors | `GlobalExceptionHandler` | Maps each exception to its status in the one shared `ApiError` shape. | HTTP only |

**State after the first request:** booking 3 exists, its history has one `CREATED` event carrying key K and the price, and K maps to booking 3. **State after the retry: exactly the same.**
