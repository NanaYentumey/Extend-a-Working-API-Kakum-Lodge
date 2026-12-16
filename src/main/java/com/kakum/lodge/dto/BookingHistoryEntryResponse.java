package com.kakum.lodge.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

/**
 * One event in a booking's history.
 *
 * @param type {@code CREATED}, {@code CHANGED}, {@code CANCELLED} or {@code DELETED}
 * @param occurredAt when it happened
 * @param booking the booking as it was after the event
 * @param price the price that applied; omitted if the cabin no longer exists, or for a
 *     front-desk stay longer than a year
 * @param idempotencyKey the key a guest booking was made with; omitted otherwise
 * @param reason why the booking was cancelled; omitted otherwise
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookingHistoryEntryResponse(String type, Instant occurredAt, BookingResponse booking,
                                          PriceResponse price, String idempotencyKey,
                                          String reason) {
}
