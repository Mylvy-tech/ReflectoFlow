package com.mylvy.reflectoflow.support;

import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkEmailInUseException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestConfiguration(proxyBeanMethods = false)
public class SubcontractorTestConfiguration {
    public static final String OWNER_TOKEN = "rfs72-test-owner";
    public static final String SUBCONTRACTOR_TOKEN = "rfs72-test-subcontractor";
    public static final String SUBCONTRACTOR_CLERK_USER_ID = "user_rfs72_test_subcontractor";
    // US-18: a signed-in Client. The emails match testClient in frontend/tests/shared/data/accountDetails.ts
    public static final String CLIENT_TOKEN = "rfs19-test-client";
    public static final String CLIENT_CLERK_USER_ID = "user_rfs19_test_client";
    static final List<String> CLIENT_EMAILS =
            List.of("e2e-client-chromium@example.com", "e2e-client-mobile-safari@example.com",
                    // US-11: other addresses, so the approval tests never delete the requests of "My requests"
                    "e2e-client-requests-chromium@example.com", "e2e-client-requests-mobile-safari@example.com");

    @Bean
    @Primary
    ReactiveJwtDecoder testAccounts() {
        return token -> {
            String role;
            String userId;
            if (OWNER_TOKEN.equals(token)) {
                role = "OWNER";
                userId = "user_rfs72_test_owner";
            } else if (SUBCONTRACTOR_TOKEN.equals(token)) {
                role = "SUBCONTRACTOR";
                userId = SUBCONTRACTOR_CLERK_USER_ID;
            } else if (CLIENT_TOKEN.equals(token)) {
                role = "CLIENT";
                userId = CLIENT_CLERK_USER_ID;
            } else {
                return Mono.error(new BadJwtException("Unknown test session token"));
            }
            return Mono.just(Jwt.withTokenValue(token)
                    .header("alg", "RS256")
                    .subject(userId)
                    .claim("role", role)
                    .build());
        };
    }

    @Bean
    @Primary
    ClerkInvitationClient testInvitations() {
        var invitations = mock(ClerkInvitationClient.class);
        var delivered = new ConcurrentHashMap<String, TestInvitation>();
        var failedFirstDelivery = ConcurrentHashMap.<Integer>newKeySet();
        when(invitations.findSubcontractorIdentity(anyString())).thenReturn(Mono.empty());
        when(invitations.findVerifiedEmails(anyString())).thenReturn(Mono.just(List.of()));
        when(invitations.findVerifiedEmails(CLIENT_CLERK_USER_ID)).thenReturn(Mono.just(CLIENT_EMAILS));
        when(invitations.hasEmailInUse(anyString())).thenAnswer(call -> {
            String email = call.getArgument(0);
            if (email.endsWith("@lookup-unavailable.example.com")) {
                return Mono.error(new IllegalStateException("Clerk is unavailable"));
            }
            return Mono.just(email.endsWith("@clerk-account.example.com")
                    || email.endsWith("@pending-invitation.example.com") || delivered.containsKey(email));
        });
        when(invitations.findInvitationForSubcontractor(anyString(), anyInt())).thenAnswer(call -> {
            String email = call.getArgument(0);
            int subcontractorId = call.getArgument(1);
            return Mono.justOrEmpty(delivered.get(email))
                    .filter(invitation -> invitation.subcontractorId() == subcontractorId)
                    .map(TestInvitation::id);
        });
        when(invitations.send(anyString(), anyInt())).thenAnswer(call ->
                invitations.send(call.getArgument(0), call.getArgument(1), UUID.randomUUID()));
        when(invitations.send(anyString(), anyInt(), any(UUID.class))).thenAnswer(call -> {
            String email = call.getArgument(0);
            int subcontractorId = call.getArgument(1);
            UUID attemptId = call.getArgument(2);
            return Mono.defer(() -> {
                if (email.endsWith("@delivery-fails.example.com")
                        || (email.endsWith("@retry-succeeds.example.com") && failedFirstDelivery.add(subcontractorId))) {
                    return Mono.error(new IllegalStateException("Clerk is unavailable"));
                }
                if (email.endsWith("@invited-during-save.example.com")) {
                    return Mono.error(new ClerkEmailInUseException());
                }

                boolean responseLost = email.endsWith("@response-lost.example.com");
                String id = (responseLost ? "inv_lost_" : "inv_") + subcontractorId;
                var existing = delivered.putIfAbsent(email, new TestInvitation(subcontractorId, id, attemptId));
                if (existing != null) {
                    return Mono.error(new ClerkEmailInUseException());
                }
                return responseLost ? Mono.error(new IllegalStateException("Clerk response lost")) : Mono.just(id);
            });
        });
        when(invitations.revokePendingInvitation(anyString(), anyInt(), any(UUID.class), nullable(String.class)))
                .thenAnswer(call -> {
                    String email = call.getArgument(0);
                    int subcontractorId = call.getArgument(1);
                    UUID attemptId = call.getArgument(2);
                    String expectedId = call.getArgument(3);
                    return Mono.fromSupplier(() -> {
                        var invitation = delivered.get(email);
                        return invitation != null && invitation.subcontractorId() == subcontractorId
                                && invitation.attemptId().equals(attemptId)
                                && (expectedId == null || expectedId.equals(invitation.id()))
                                && delivered.remove(email, invitation);
                    });
                });
        return invitations;
    }

    private record TestInvitation(int subcontractorId, String id, UUID attemptId) {
    }
}
