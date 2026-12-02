package com.lifelink.controller;

import com.lifelink.email.UnsubscribeTokenService;
import com.lifelink.entity.User;
import com.lifelink.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

/**
 * Public unsubscribe controller with signed token for one-click unsubscribe.
 * Accessible without authentication.
 */
@Controller
@RequiredArgsConstructor
public class UnsubscribeController {
    
    private final UnsubscribeTokenService tokenService;
    private final UserRepository users;
    
    @PreAuthorize("permitAll()")
    @GetMapping("/unsubscribe")
    public String showUnsubscribePage(@RequestParam String token, Model model) {
        Long userId = tokenService.validateToken(token);
        
        if (userId == null) {
            model.addAttribute("error", "Invalid or expired unsubscribe link");
            return "unsubscribe-error";
        }
        
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        
        boolean alreadyUnsubscribed = user.getEmailUnsubscribedAt() != null;
        
        model.addAttribute("email", maskEmail(user.getEmail()));
        model.addAttribute("alreadyUnsubscribed", alreadyUnsubscribed);
        model.addAttribute("token", token);
        
        return "unsubscribe";
    }
    
    @PreAuthorize("permitAll()")
    @PostMapping("/unsubscribe")
    @ResponseBody
    public String unsubscribe(@RequestParam String token) {
        Long userId = tokenService.validateToken(token);
        
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token");
        }
        
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        
        if (user.getEmailUnsubscribedAt() == null) {
            user.setEmailUnsubscribedAt(LocalDateTime.now());
            user.setEmailAlertsEnabled(false);
            users.save(user);
        }
        
        return "success";
    }
    
    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@");
        if (parts[0].length() <= 2) {
            return "***@" + parts[1];
        }
        return parts[0].charAt(0) + "***@" + parts[1];
    }
}
