package com.mylvy.reflectoflow.PresentationLayer.Authorization;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuthResponseDTOTest {

    @Test
    void owner_returnsCorrectUserIdAndRole() {
        AuthResponseDTO response =
                new AuthResponseDTO("user_123", "OWNER");

        assertEquals("user_123", response.userId());
        assertEquals("OWNER", response.role());
    }

    @Test
    void client_returnsCorrectUserIdAndRole() {
        AuthResponseDTO response =
                new AuthResponseDTO("user_456", "CLIENT");

        assertEquals("user_456", response.userId());
        assertEquals("CLIENT", response.role());
    }

    @Test
    void subcontractor_returnsCorrectUserIdAndRole() {
        AuthResponseDTO response =
                new AuthResponseDTO("user_789", "SUBCONTRACTOR");

        assertEquals("user_789", response.userId());
        assertEquals("SUBCONTRACTOR", response.role());
    }
}