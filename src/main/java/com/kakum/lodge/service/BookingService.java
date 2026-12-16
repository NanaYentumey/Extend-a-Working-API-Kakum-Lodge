package com.kakum.lodge.service;

import com.kakum.lodge.dto.BookingRequest;
import com.kakum.lodge.dto.BookingResponse;
import com.kakum.lodge.exception.BadRequestException;
import com.kakum.lodge.exception.NotFoundException;
import com.kakum.lodge.model.Booking;
import com.kakum.lodge.repository.BookingRepository;
import com.kakum.lodge.repository.CabinRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BookingService {

    private final BookingRepository bookings;
    private final CabinRepository cabins;
    private final BookingHistoryService history;
    private final BookingResponseMapper mapper;
    private final BookingWriteLock writeLock;

    public BookingService(BookingRepository bookings, CabinRepository cabins,
            BookingHistoryService history, BookingResponseMapper mapper,
            BookingWriteLock writeLock) {
        this.bookings = bookings;
        this.cabins = cabins;
        this.history = history;
        this.mapper = mapper;
        this.writeLock = writeLock;
    }

    public List<BookingResponse> list(Long cabinId) {
        List<Booking> found = cabinId == null ? bookings.findAll() : bookings.findByCabinId(cabinId);
        return found.stream().map(mapper::toBookingResponse).toList();
    }

    public BookingResponse get(Long id) { return mapper.toBookingResponse(find(id)); }

    public BookingResponse create(BookingRequest r) {
        return writeLock.call(() -> {
            checkRequest(r);
            Booking saved = bookings.save(new Booking(null, r.cabinId(), r.checkIn(), r.checkOut(),
                    r.guests(), r.guestName(), r.phone()));
            history.recordCreated(saved);
            return mapper.toBookingResponse(saved);
        });
    }

    public BookingResponse update(Long id, BookingRequest r) {
        return writeLock.call(() -> {
            Booking previous = find(id);
            checkRequest(r);
            Booking saved = bookings.save(new Booking(id, r.cabinId(), r.checkIn(), r.checkOut(),
                    r.guests(), r.guestName(), r.phone()));
            history.recordChanged(previous, saved);
            return mapper.toBookingResponse(saved);
        });
    }

    public void delete(Long id) {
        writeLock.run(() -> {
            Booking deleted = find(id);
            bookings.deleteById(id);
            history.recordDeleted(deleted);
        });
    }

    private void checkRequest(BookingRequest r) {
        if (!cabins.existsById(r.cabinId())) {
            throw new NotFoundException("Cabin " + r.cabinId() + " not found");
        }
        if (!r.checkOut().isAfter(r.checkIn())) {
            throw new BadRequestException("Check-out must be after check-in");
        }
    }

    private Booking find(Long id) {
        return bookings.findById(id).orElseThrow(() -> new NotFoundException("Booking " + id + " not found"));
    }
}
