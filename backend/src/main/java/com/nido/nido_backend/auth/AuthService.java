package com.nido.nido_backend.auth;

import com.nido.nido_backend.auth.dto.LoginRequest;
import com.nido.nido_backend.demo.DemoContentSeeder;
import com.nido.nido_backend.refresh_token.dto.RefreshTokenDto;
import com.nido.nido_backend.user.dto.RegisterUserRequest;
import com.nido.nido_backend.user.UserEntity;
import com.nido.nido_backend.refresh_token.RefreshTokenService;
import com.nido.nido_backend.user.UserService;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UserService userService;
    private final DemoContentSeeder demoContentSeeder;

    private final long demoUserExp;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            UserService userService,
            DemoContentSeeder demoContentSeeder,
            @Value("${demo.user.expiration}") long demoUserExp) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.userService = userService;
        this.demoContentSeeder = demoContentSeeder;
        this.demoUserExp = demoUserExp;
    }

    public UserEntity signup(RegisterUserRequest input) {
        return userService.saveUser(input, false);
    }

    public UserEntity authenticate(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getPassword()
                )
        );

        return userService.findByEmail(request.getEmail());
    }

    @Transactional
    public RefreshTokenDto signin(LoginRequest request) {

        UserEntity user = authenticate(request);
        refreshTokenService.deleleTokenByUserId(user.getUserId());

        String accessToken = jwtService.generateToken(user.getUserId(), user.getEmail());
        String refreshToken = refreshTokenService.createRefreshToken(user.getUserId(), false);

        RefreshTokenDto refreshTokenDto = new RefreshTokenDto();
        refreshTokenDto.setAccessToken(accessToken);
        refreshTokenDto.setExpiration(jwtService.extractExpiration(accessToken));
        refreshTokenDto.setRefreshToken(refreshToken);

        return refreshTokenDto;
    }

    public UserEntity signupDemo() {
        RegisterUserRequest input = new RegisterUserRequest();
        input.setFirstName("Demo");
        input.setLastName("User");
        input.setEmail("demo-" + UUID.randomUUID() + "@demo.nido");
        input.setPassword(UUID.randomUUID().toString());

        return userService.saveUser(input, true);
    }

    @Transactional
    public RefreshTokenDto signinDemo() {
        UserEntity user = signupDemo();
        demoContentSeeder.seed(user.getUserId().toString());

        String accessToken = jwtService.generateToken(user.getUserId(), user.getEmail(), demoUserExp);
        String refreshToken = refreshTokenService.createRefreshToken(user.getUserId(), true);

        RefreshTokenDto refreshTokenDto = new RefreshTokenDto();
        refreshTokenDto.setAccessToken(accessToken);
        refreshTokenDto.setExpiration(jwtService.extractExpiration(accessToken));
        refreshTokenDto.setRefreshToken(refreshToken);

        return refreshTokenDto;
    }
}
