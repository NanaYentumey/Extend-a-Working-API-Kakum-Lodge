package com.kakum.lodge.repository;

import com.kakum.lodge.model.BookingEvent;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import org.springframework.stereotype.Repository;

/**
 * Stores booking events. Events can be appended and read but never changed or removed, so no
 * code path can rewrite a booking's history.
 */
@Repository
public class BookingHistoryRepository {

    private final Map<Long, List<BookingEvent>> eventsByBooking = new ConcurrentHashMap<>();

    /** Adds {@code event} after any events already recorded for its booking. */
    public void append(BookingEvent event) {
        eventsByBooking.merge(event.bookingId(), List.of(event),
                (recorded, added) -> Stream.concat(recorded.stream(), added.stream()).toList());
    }

    /** Returns the events recorded for a booking, oldest first; empty if there are none. */
    public List<BookingEvent> findByBookingId(Long bookingId) {
        return eventsByBooking.getOrDefault(bookingId, List.of());
    }

    /** Returns the most recent event recorded for a booking, if any. */
    public Optional<BookingEvent> findLatest(Long bookingId) {
        List<BookingEvent> events = findByBookingId(bookingId);
        return events.isEmpty() ? Optional.empty() : Optional.of(events.getLast());
    }
}
