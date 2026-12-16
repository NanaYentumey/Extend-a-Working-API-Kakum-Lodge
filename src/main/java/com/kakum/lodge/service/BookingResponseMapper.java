package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingConfirmationResponse;
import com.kakum.lodge.dto.BookingHistoryEntryResponse;
import com.kakum.lodge.dto.BookingResponse;
import com.kakum.lodge.dto.CancellationResponse;
import com.kakum.lodge.dto.NightlyChargeResponse;
import com.kakum.lodge.dto.PriceResponse;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.BookingEvent;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.model.StayPeriod;
import java.util.List;
import org.springframework.stereotype.Component;

/** Turns bookings, prices and history events into the response objects the API returns. */
@Component
public class BookingResponseMapper {

    /** Returns the front desk's view of a booking. */
    public BookingResponse toBookingResponse(Booking booking) {
        return new BookingResponse(booking.getId(), booking.getCabinId(), booking.getCheckIn(),
                booking.getCheckOut(), booking.getGuests(), booking.getGuestName(),
                booking.getPhone());
    }

    /** Returns one entry of a booking's history. */
    public BookingHistoryEntryResponse toHistoryEntry(BookingEvent event) {
        return new BookingHistoryEntryResponse(event.type().name(), event.occurredAt(),
                toBookingResponse(event.booking()), toPriceResponse(event.price()),
                event.idempotencyKey(), event.reason());
    }

    /**
     * Returns the confirmation of a guest booking, built from the event that created it. A guest
     * booking has at most {@link BookingRules#MAX_NIGHTS} nights, so the count fits an int.
     */
    public BookingConfirmationResponse toConfirmation(BookingEvent created) {
        Booking booking = created.booking();
        int nights = Math.toIntExact(StayPeriod.of(booking).nights());
        return new BookingConfirmationResponse(booking.getId(), booking.getCabinId(),
                booking.getCheckIn(), booking.getCheckOut(), nights,
                booking.getGuests(), booking.getGuestName(), booking.getPhone(),
                toPriceResponse(created.price()), created.occurredAt());
    }

    /** Returns a cancellation, built from the event that recorded it. */
    public CancellationResponse toCancellation(BookingEvent cancelled) {
        return new CancellationResponse(cancelled.bookingId(), cancelled.reason(),
                cancelled.occurredAt());
    }

    /** Returns a price night by night, or {@code null} when no price was recorded. */
    private PriceResponse toPriceResponse(PriceQuote price) {
        if (price == null) {
            return null;
        }
        List<NightlyChargeResponse> charges = price.nightlyCharges().stream()
                .map(charge -> new NightlyChargeResponse(charge.date(), charge.rate()))
                .toList();
        return new PriceResponse(charges, price.total());
    }
}
