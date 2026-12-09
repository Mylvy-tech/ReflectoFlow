package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// No Mono here (the token service does not wait for anything), so plain JUnit is enough.
class TrackingTokenServiceTest {

    private final TrackingTokenService tokenService = new TrackingTokenService();

    // Fails if the token gets shorter (weaker), or uses characters that break a URL (+ / =)
    @Test
    void newToken_is43UrlSafeCharacters() {
        String token = tokenService.newToken();

        // 32 bytes in Base64 without padding = 43 characters
        assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+");
    }

    // Fails if the token is not random (for example a counter or a fixed value)
    @Test
    void newToken_isDifferentEachTime() {
        assertThat(tokenService.newToken()).isNotEqualTo(tokenService.newToken());
    }

    // Fails if the algorithm or the encoding changes. The expected value is the official SHA-256
    // test vector for "abc". The Playwright helper (database.ts) must give the same value.
    @Test
    void hash_isSha256InLowercaseHex() {
        assertThat(tokenService.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    // Fails if the token itself would be stored, or if the same token could give another hash
    @Test
    void hash_isNotTheToken_andIsTheSameEveryTime() {
        String token = tokenService.newToken();

        assertThat(tokenService.hash(token)).isNotEqualTo(token).isEqualTo(tokenService.hash(token));
    }
}
