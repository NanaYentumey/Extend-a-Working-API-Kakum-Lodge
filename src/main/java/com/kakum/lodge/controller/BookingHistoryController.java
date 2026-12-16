package com.kakum.lodge.controller;

import com.kakum.lodge.dto.BookingHistoryEntryResponse;
import com.kakum.lodge.service.BookingHistoryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets anyone reconstruct what happened to a booking, even after it was cancelled or deleted. */
@RestController
@RequestMapping("/api/bookings/{bookingId}/history")
public class BookingHistoryController {

    private final BookingHistoryService service;

    public BookingHistoryController(BookingHistoryService service) {
        this.service = service;
    }

    /** Returns every recorded event for a booking, oldest first. */
    @GetMapping
    public List<BookingHistoryEntryResponse> history(@PathVariable Long bookingId) {
        return service.historyOf(bookingId);
    }
}
