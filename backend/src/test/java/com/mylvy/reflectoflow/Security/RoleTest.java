package com.mylvy.reflectoflow.Security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoleTest {

    @Test
    void clientRole_exists() {
        assertEquals(Role.CLIENT, Role.valueOf("CLIENT"));
    }

    @Test
    void subcontractorRole_exists() {
        assertEquals(Role.SUBCONTRACTOR, Role.valueOf("SUBCONTRACTOR"));
    }

    @Test
    void ownerRole_exists() {
        assertEquals(Role.OWNER, Role.valueOf("OWNER"));
    }

    @Test
    void invalidRole_throwsException() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Role.valueOf("ADMIN")
        );
    }

    @Test
    void visitorRole_throwsException() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Role.valueOf("VISITOR")
        );
    }
}