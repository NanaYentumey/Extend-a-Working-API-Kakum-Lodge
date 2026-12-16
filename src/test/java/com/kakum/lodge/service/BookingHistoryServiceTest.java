package com.kakum.lodge.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kakum.lodge.dto.BookingHistoryEntryResponse;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.model.NightlyCharge;
import com.kakum.lodge.model.PriceQuote;
import com.kakum.lodge.repository.BookingHistoryRepository;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Checks that a booking keeps the price it was given when rates change, which is what seasonal
 * pricing will do.
 */
class BookingHistoryServiceTest {

    private static final Booking BOOKING = new Booking(7L, 1L, LocalDate.parse("2027-01-08"),
            LocalDate.parse("2027-01-11"), 2, "Ama Mensah", "0241234567");

    private final CabinRepository cabins = new CabinRepository();

    /** Charges whatever {@link #rate} is at the moment of quoting. */
    private BigDecimal rate = new BigDecimal("650.00");

    private BookingHistoryService service;

    @BeforeEach
    void setUp() {
        PricingPolicy changeableRate = (cabin, stay) -> PriceQuote.of(stay.nightDates().stream()
                .map(night -> new NightlyCharge(night, rate))
                .toList());
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T09:00:00Z"), ZoneOffset.UTC);
        service = new BookingHistoryService(new BookingHistoryRepository(),
                new BookingRepository(), cabins, changeableRate, clock,
                new BookingResponseMapper());
    }

    @Test
    void keepsTheAgreedPriceWhenOnlyGuestDetailsChange() {
        service.recordCreated(BOOKING);
        rate = new BigDecimal("900.00");

        service.recordChanged(BOOKING, withGuestName("Ama Owusu"));

        assertEquals(new BigDecimal("1950.00"), latestTotal());
    }

    @Test
    void repricesWhenTheDatesChange() {
        service.recordCreated(BOOKING);
        rate = new BigDecimal("900.00");

        service.recordChanged(BOOKING, withCheckOut("2027-01-10"));

        assertEquals(new BigDecimal("1800.00"), latestTotal());
    }

    @Test
    void keepsTheAgreedPriceWhenTheBookingIsDeleted() {
        service.recordCreated(BOOKING);
        rate = new BigDecimal("900.00");

        service.recordDeleted(BOOKING);

        assertEquals(new BigDecimal("1950.00"), latestTotal());
    }

    @Test
    void recordsNoPriceWhenTheCabinNoLongerExists() {
        cabins.deleteById(1L);

        service.recordCreated(BOOKING);

        assertNull(service.historyOf(7L).getFirst().price());
    }

    @Test
    void recordsNoPriceForAFrontDeskStayLongerThanAYear() {
        Booking tenYears = new Booking(8L, 1L, LocalDate.parse("2027-01-01"),
                LocalDate.parse("2037-01-01"), 1, "Kofi Boateng", "0207654321");

        service.recordCreated(tenYears);

        assertNull(service.historyOf(8L).getFirst().price());
    }

    @Test
    void recordsNoPriceForAStaySoLongItsNightCountOverflowsAnInt() {
        LocalDate checkIn = LocalDate.parse("2027-01-01");
        Booking overflowing = new Booking(8L, 1L, checkIn, checkIn.plusDays(1L << 31), 1,
                "Kofi Boateng", "0207654321");

        service.recordCreated(overflowing);

        assertNull(service.historyOf(8L).getFirst().price());
    }

    @Test
    void pricesAFrontDeskStayOfExactlyAYear() {
        Booking oneYear = new Booking(8L, 1L, LocalDate.parse("2028-01-01"),
                LocalDate.parse("2029-01-01"), 1, "Kofi Boateng", "0207654321");

        service.recordCreated(oneYear);

        assertEquals(366, service.historyOf(8L).getFirst().price().nightlyCharges().size());
    }

    @Test
    void findsNoCreationForABookingWhoseHistoryStartedWithAChange() {
        service.recordChanged(BOOKING, withGuestName("Ama Owusu"));

        assertTrue(service.findCreated(BOOKING.getId()).isEmpty());
    }

    private BigDecimal latestTotal() {
        List<BookingHistoryEntryResponse> entries = service.historyOf(7L);
        return entries.getLast().price().total();
    }

    private static Booking withGuestName(String guestName) {
        return new Booking(BOOKING.getId(), BOOKING.getCabinId(), BOOKING.getCheckIn(),
                BOOKING.getCheckOut(), BOOKING.getGuests(), guestName, BOOKING.getPhone());
    }

    private static Booking withCheckOut(String checkOut) {
        return new Booking(BOOKING.getId(), BOOKING.getCabinId(), BOOKING.getCheckIn(),
                LocalDate.parse(checkOut), BOOKING.getGuests(), BOOKING.getGuestName(),
                BOOKING.getPhone());
    }
}
