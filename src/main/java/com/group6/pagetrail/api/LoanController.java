package com.group6.pagetrail.api;

import com.group6.pagetrail.api.dto.LoanDto;
import com.group6.pagetrail.api.dto.LoanRequest;
import com.group6.pagetrail.service.LoanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/loans")
@Tag(name = "Loans", description = "Borrow, return and renew")
public class LoanController {

    private final LoanService loanService;

    public LoanController(LoanService loanService) { this.loanService = loanService; }

    @GetMapping
    @Operation(summary = "List loans. status = ACTIVE | OVERDUE | RETURNED | OPEN (default: latest 50)")
    public List<LoanDto> list(@RequestParam(required = false) String status) { return loanService.list(status); }

    @GetMapping("/{id}")
    public LoanDto get(@PathVariable Long id) { return loanService.get(id); }

    @PostMapping
    @Operation(summary = "Borrow a book (the service chooses the physical copy)")
    public ResponseEntity<LoanDto> borrow(@Valid @RequestBody LoanRequest request) {
        LoanDto loan = loanService.borrow(request.memberId(), request.bookId());
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(loan.id()).toUri()).body(loan);
    }

    @PostMapping("/{id}/return")
    @Operation(summary = "Return a book; fine is calculated, the copy is routed asynchronously")
    public LoanDto returnLoan(@PathVariable Long id) { return loanService.returnLoan(id); }

    @PostMapping("/{id}/renew")
    public LoanDto renew(@PathVariable Long id) { return loanService.renew(id); }
}
