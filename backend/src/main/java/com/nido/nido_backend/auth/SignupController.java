package com.nido.nido_backend.auth;

import com.nido.nido_backend.user.dto.RegisterUserRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequestMapping("/auth")
@RestController
@ConditionalOnProperty(name = "signup.enabled", havingValue = "true")
public class SignupController {

    private final AuthService authService;

    public SignupController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    public ResponseEntity<Void> register(@RequestBody RegisterUserRequest registerUserRequest) {
        authService.signup(registerUserRequest);

        return ResponseEntity.ok().build();
    }
}
