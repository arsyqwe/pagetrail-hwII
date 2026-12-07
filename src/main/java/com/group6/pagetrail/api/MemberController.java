package com.group6.pagetrail.api;

import com.group6.pagetrail.api.dto.*;
import com.group6.pagetrail.service.MemberService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/v1/members")
@Tag(name = "Members", description = "Members, trust score and notifications")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) { this.memberService = memberService; }

    @GetMapping
    public List<MemberDto> list() { return memberService.list(); }

    @GetMapping("/{id}")
    public MemberDto get(@PathVariable Long id) { return memberService.get(id); }

    @PostMapping
    public ResponseEntity<MemberDto> create(@Valid @RequestBody MemberRequest request) {
        MemberDto created = memberService.create(request);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri()).body(created);
    }

    @GetMapping("/{id}/loans")
    public List<LoanDto> loans(@PathVariable Long id) { return memberService.loans(id); }

    @GetMapping("/{id}/notifications")
    public List<NotificationDto> notifications(@PathVariable Long id) { return memberService.notifications(id); }

    @PostMapping("/{id}/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable Long id) { memberService.markNotificationsRead(id); }
}
