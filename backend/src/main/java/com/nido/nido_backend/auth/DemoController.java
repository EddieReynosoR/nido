package com.nido.nido_backend.auth;

import com.nido.nido_backend.auth.dto.TokensResponse;
import com.nido.nido_backend.refresh_token.dto.RefreshTokenDto;
import com.nido.nido_backend.shared.util.CookieUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequestMapping("/auth")
@RestController
@ConditionalOnProperty(name = "demo.enabled", havingValue = "true")
public class DemoController {

    private final AuthService authService;
    private final CookieUtils cookieUtils;

    public DemoController(AuthService authService, CookieUtils cookieUtils) {
        this.authService = authService;
        this.cookieUtils = cookieUtils;
    }

    @PostMapping("/demo")
    public ResponseEntity<TokensResponse> demo() {
        RefreshTokenDto refreshTokenDto = authService.signinDemo();
        ResponseCookie cookie = cookieUtils.createRefreshTokenCookie(refreshTokenDto.getRefreshToken());

        TokensResponse response = new TokensResponse(refreshTokenDto.getAccessToken(), refreshTokenDto.getExpiration());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }
}
