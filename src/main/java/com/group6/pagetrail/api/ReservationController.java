package com.group6.pagetrail.api;

import com.group6.pagetrail.api.dto.ReservationDto;
import com.group6.pagetrail.api.dto.ReservationRequest;
import com.group6.pagetrail.service.ReservationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reservations")
@Tag(name = "Reservations", description = "Waitlist for books with no copy on the shelf")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) { this.reservationService = reservationService; }

    @GetMapping
    public List<ReservationDto> list() { return reservationService.listLive(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationDto create(@Valid @RequestBody ReservationRequest request) {
        return reservationService.create(request.memberId(), request.bookId());
    }

    @DeleteMapping("/{id}")
    public ReservationDto cancel(@PathVariable Long id) { return reservationService.cancel(id); }
}
