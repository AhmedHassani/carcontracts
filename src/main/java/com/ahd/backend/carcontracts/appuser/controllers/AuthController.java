package com.ahd.backend.carcontracts.appuser.controllers;

import com.ahd.backend.carcontracts.appuser.dto.AuthResponse;
import com.ahd.backend.carcontracts.appuser.dto.AuthRequest;
import com.ahd.backend.carcontracts.appuser.dto.RefreshRequest;
import com.ahd.backend.carcontracts.appuser.dto.CreateUserRequest;
import com.ahd.backend.carcontracts.appuser.services.AuthService;
import com.ahd.backend.carcontracts.util.base.ApiResponse;
import lombok.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("${application.api.base-path}/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

       @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Validated @RequestBody AuthRequest req,
            @RequestHeader(value = "x-device-id", required = false) String deviceId,
            @RequestHeader(value = "x-fcm-token", required = false) String fcmToken) {

        req.setDeviceId(deviceId);
        req.setFcmToken(fcmToken);

        AuthResponse authResponse = authService.login(req);
        return ResponseEntity.ok(authResponse);
    }

    /**
     * Ends the current session and, just as importantly, detaches this device
     * from the account so push notifications stop being delivered to it.
     */
    @PostMapping("/logout")
    public ResponseEntity<Object> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "x-fcm-token", required = false) String fcmToken) {

        authService.logout(authorization, fcmToken);

        var response = ApiResponse.builder()
                .message("Logged out successfully")
                .code(200)
                .date(Instant.now())
                .success(true)
                .build();
        return ResponseEntity.ok(response);
    }
  @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody RefreshRequest req) {
        AuthResponse authResponse = authService.refresh(req);
        return ResponseEntity.ok(authResponse);
    }

 @PostMapping("/register")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Object> createUser(@Validated @RequestBody CreateUserRequest request) {
        authService.createUser(request);
        var response = ApiResponse.builder()
                .message("User created successfully")
                .code(200)
                .date(Instant.now())
                .success(true)
                .build();
        return ResponseEntity.ok(response);
    }
}
