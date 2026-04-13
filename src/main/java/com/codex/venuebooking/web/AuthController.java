package com.codex.venuebooking.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
// Exposes the custom login screen used by Spring Security.
public class AuthController {

    @GetMapping("/login")
    public String login() {
        return "login";
    }
}
