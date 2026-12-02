package com.example.demo.controller;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import com.example.demo.model.service.EnrollmentService;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class EnrollmentApiController {
    private final EnrollmentService enrollments;

    @PostMapping("/api/enrollments")
    public Map<String, String> enroll(@RequestParam List<Long> postIds, Principal principal) {
        if (postIds.isEmpty() || postIds.stream().anyMatch(id -> id == null || id < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "모집글 번호는 양의 정수여야 합니다.");
        }
        int count = enrollments.confirm(postIds, principal.getName());
        return Map.of("username", principal.getName(), "message", count + "개 모집글 신청이 확정되었습니다.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> conflict(IllegalArgumentException e) {
        return Map.of("error", e.getMessage());
    }
}
