package com.langgram.check;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CheckController {

    private final TextCheckService textCheckService;

    public CheckController(TextCheckService textCheckService) {
        this.textCheckService = textCheckService;
    }

    @PostMapping("/api/v1/check")
    public CheckResponse check(@Valid @RequestBody CheckRequest request) {
        return textCheckService.check(request);
    }
}
