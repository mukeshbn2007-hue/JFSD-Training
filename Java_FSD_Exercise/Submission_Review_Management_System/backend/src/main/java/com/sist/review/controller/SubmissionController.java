package com.sist.review.controller;

import com.sist.review.dto.ReviewRequest;
import com.sist.review.dto.SubmissionRequest;
import com.sist.review.dto.SubmissionResponse;
import com.sist.review.model.SubmissionStatus;
import com.sist.review.security.AuthenticatedUser;
import com.sist.review.service.SubmissionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/submissions")
public class SubmissionController {

    private final SubmissionService service;

    public SubmissionController(SubmissionService service) {
        this.service = service;
    }

    // ---- CONTRIBUTOR ----

    @PostMapping
    @PreAuthorize("hasRole('CONTRIBUTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public SubmissionResponse create(@AuthenticationPrincipal AuthenticatedUser user,
                                     @Valid @RequestBody SubmissionRequest req) {
        return service.create(user, req);
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('CONTRIBUTOR')")
    public List<SubmissionResponse> mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.listMine(user);
    }

    @PutMapping("/{id}/resubmit")
    @PreAuthorize("hasRole('CONTRIBUTOR')")
    public SubmissionResponse resubmit(@AuthenticationPrincipal AuthenticatedUser user,
                                       @PathVariable String id,
                                       @Valid @RequestBody SubmissionRequest req) {
        return service.resubmit(user, id, req);
    }

    // ---- REVIEWER ----

    @GetMapping
    @PreAuthorize("hasRole('REVIEWER')")
    public List<SubmissionResponse> all(@RequestParam(required = false) SubmissionStatus status) {
        return service.listAll(status);
    }

    @PatchMapping("/{id}/review")
    @PreAuthorize("hasRole('REVIEWER')")
    public SubmissionResponse review(@AuthenticationPrincipal AuthenticatedUser user,
                                     @PathVariable String id,
                                     @Valid @RequestBody ReviewRequest req) {
        return service.review(user, id, req);
    }

    // ---- BOTH (ownership enforced in service) ----

    @GetMapping("/{id}")
    public SubmissionResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        return service.get(user, id);
    }
}
