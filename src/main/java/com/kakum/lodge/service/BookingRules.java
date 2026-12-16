package com.kakum.lodge.service;

import com.kakum.lodge.exception.BookingRuleViolationException;
import com.kakum.lodge.exception.CabinUnavailableException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.BookingIntent;
import com.kakum.lodge.model.Cabin;
import com.kakum.lodge.model.StayPeriod;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/** Decides whether a guest can book the stay they asked for. */
@Component
public class BookingRules {

    /**
     * The longest stay a guest can book. Longer stays are arranged with the front desk; the limit
     * also keeps every quote, response and history event a bounded size.
     */
    public static final int MAX_NIGHTS = 30;

    private final CabinRepository cabins;
    private final BookingRepository bookings;
    private final Clock clock;

    /** Creates the rules; the clock decides what "today" is. */
    public BookingRules(CabinRepository cabins, BookingRepository bookings, Clock clock) {
        this.cabins = cabins;
        this.bookings = bookings;
        this.clock = clock;
    }

    /**
     * Returns the cabin a guest asked to book, after checking the stay can be booked in it.
     *
     * @throws NotFoundException if the cabin does not exist
     * @throws BookingRuleViolationException if the stay starts in the past, is too long, or has
     *     more guests than the cabin sleeps
     * @throws CabinUnavailableException if any night is already booked
     */
    public Cabin cabinToBook(BookingIntent intent) {
        Long cabinId = intent.cabinId();
        Cabin cabin = cabins.findById(cabinId)
                .orElseThrow(() -> NotFoundException.cabin(cabinId));
        checkDates(intent.stay());
        checkGuestsFit(cabin, intent.guests());
        checkNightsAreFree(cabin, intent.stay());
        return cabin;
    }

    private void checkDates(StayPeriod stay) {
        if (stay.checkIn().isBefore(LocalDate.now(clock))) {
            throw new BookingRuleViolationException("checkIn", "must be today or later");
        }
        if (stay.nights() > MAX_NIGHTS) {
            throw new BookingRuleViolationException("checkOut",
                    "a stay can be at most " + MAX_NIGHTS + " nights");
        }
    }

    private void checkGuestsFit(Cabin cabin, int guests) {
        if (guests > cabin.getSleeps()) {
            throw new BookingRuleViolationException("guests",
                    "Cabin " + cabin.getId() + " sleeps at most " + cabin.getSleeps());
        }
    }

    private void checkNightsAreFree(Cabin cabin, StayPeriod stay) {
        bookings.findByCabinId(cabin.getId()).stream()
                .map(StayPeriod::of)
                .filter(stay::overlaps)
                .findFirst()
                .ifPresent(booked -> {
                    throw new CabinUnavailableException(cabin.getId(), booked.checkIn(),
                            booked.checkOut());
                });
    }
}
