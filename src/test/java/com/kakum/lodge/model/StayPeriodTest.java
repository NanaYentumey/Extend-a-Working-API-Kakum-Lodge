package com.kakum.lodge.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class StayPeriodTest {

    /** The nights of 20, 21 and 22 December. */
    private static final StayPeriod BOOKED = stay("2026-12-20", "2026-12-23");

    @Test
    void identicalStaysOverlap() {
        assertTrue(BOOKED.overlaps(stay("2026-12-20", "2026-12-23")));
    }

    @Test
    void aStayInsideAnotherOverlaps() {
        assertTrue(BOOKED.overlaps(stay("2026-12-21", "2026-12-22")));
    }

    @Test
    void aStayAroundAnotherOverlaps() {
        assertTrue(BOOKED.overlaps(stay("2026-12-19", "2026-12-24")));
    }

    @Test
    void aStayStartingDuringAnotherOverlaps() {
        assertTrue(BOOKED.overlaps(stay("2026-12-22", "2026-12-25")));
    }

    @Test
    void aStayEndingDuringAnotherOverlaps() {
        assertTrue(BOOKED.overlaps(stay("2026-12-18", "2026-12-21")));
    }

    @Test
    void checkingInOnTheDayAnotherGuestChecksOutDoesNotOverlap() {
        assertFalse(BOOKED.overlaps(stay("2026-12-23", "2026-12-26")));
    }

    @Test
    void checkingOutOnTheDayAnotherGuestChecksInDoesNotOverlap() {
        assertFalse(BOOKED.overlaps(stay("2026-12-17", "2026-12-20")));
    }

    @Test
    void separateStaysDoNotOverlap() {
        assertFalse(BOOKED.overlaps(stay("2027-01-05", "2027-01-08")));
    }

    @Test
    void countsNightsNotDays() {
        assertEquals(3, BOOKED.nights());
    }

    @Test
    void countsNightsBeyondTheRangeOfAnInt() {
        long beyondIntRange = (1L << 32) + 5;
        LocalDate checkIn = LocalDate.parse("2027-01-01");

        assertEquals(beyondIntRange,
                new StayPeriod(checkIn, checkIn.plusDays(beyondIntRange)).nights());
    }

    @Test
    void listsEachNightUpToButNotIncludingCheckOut() {
        assertEquals(
                List.of(LocalDate.parse("2026-12-20"), LocalDate.parse("2026-12-21"),
                        LocalDate.parse("2026-12-22")),
                BOOKED.nightDates());
    }

    @Test
    void rejectsACheckOutOnTheCheckInDay() {
        assertThrows(IllegalArgumentException.class, () -> stay("2026-12-20", "2026-12-20"));
    }

    @Test
    void rejectsACheckOutBeforeCheckIn() {
        assertThrows(IllegalArgumentException.class, () -> stay("2026-12-20", "2026-12-19"));
    }

    @Test
    void readsTheDatesOfAnExistingBooking() {
        Booking booking = new Booking(1L, 2L, LocalDate.parse("2026-12-20"),
                LocalDate.parse("2026-12-23"), 3, "Efua Sarpong", "0246677889");

        assertEquals(BOOKED, StayPeriod.of(booking));
    }

    private static StayPeriod stay(String checkIn, String checkOut) {
        return new StayPeriod(LocalDate.parse(checkIn), LocalDate.parse(checkOut));
    }
}
