package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkEmailInUseException;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.DuplicateSubcontractorEmailException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessResourceException;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubcontractorServiceUnitTest {
    private static final Subcontractor REQUEST = new Subcontractor(
            null, "Camille Martin", "camille@example.com", "5145550100", false, null, null, null);

    @Mock
    private SubcontractorRepository repository;

    @Mock
    private ClerkInvitationClient invitations;

    @Test
    void aFailedRosterSaveDoesNotSendAnInvitation() {
        var failure = new DataAccessResourceFailureException("Roster is unavailable");
        when(repository.existsByEmail(REQUEST.email())).thenReturn(Mono.just(false));
        when(invitations.hasEmailInUse(REQUEST.email())).thenReturn(Mono.just(false));
        when(repository.save(any(Subcontractor.class))).thenReturn(Mono.error(failure));
        SubcontractorService service = new SubcontractorServiceImpl(repository, invitations);

        StepVerifier.create(service.addSubcontractor(REQUEST))
                .expectErrorMatches(error -> error == failure)
                .verify();

        verify(invitations, never()).send(anyString(), anyInt());
    }

    @Test
    void aConfirmedClerkConflictRemovesTheNewRecordEvenIfTheOwnerDisconnects() {
        var saved = new Subcontractor(42, REQUEST.fullName(), REQUEST.email(), REQUEST.phone(),
                true, null, InvitationStatus.PENDING, null);
        var clerkResult = Sinks.<String>one();
        when(repository.existsByEmail(REQUEST.email())).thenReturn(Mono.just(false));
        when(invitations.hasEmailInUse(REQUEST.email())).thenReturn(Mono.just(false));
        when(repository.save(REQUEST.asNewActiveRecord())).thenReturn(Mono.just(saved));
        when(invitations.send(REQUEST.email(), saved.id())).thenReturn(clerkResult.asMono());
        when(repository.deleteById(saved.id())).thenReturn(Mono.empty());
        SubcontractorService service = new SubcontractorServiceImpl(repository, invitations);

        var request = service.addSubcontractor(REQUEST).subscribe();
        request.dispose();
        clerkResult.tryEmitError(new ClerkEmailInUseException());

        verify(repository).deleteById(saved.id());
    }

    @Test
    void aTemporaryCleanupFailureDoesNotLeaveTheNewRosterRecord() {
        var saved = new Subcontractor(42, REQUEST.fullName(), REQUEST.email(), REQUEST.phone(),
                true, null, InvitationStatus.PENDING, null);
        when(repository.existsByEmail(REQUEST.email())).thenReturn(Mono.just(false));
        when(invitations.hasEmailInUse(REQUEST.email())).thenReturn(Mono.just(false));
        when(repository.save(REQUEST.asNewActiveRecord())).thenReturn(Mono.just(saved));
        when(invitations.send(REQUEST.email(), saved.id())).thenReturn(Mono.error(new ClerkEmailInUseException()));
        when(repository.deleteById(saved.id()))
                .thenReturn(Mono.error(new TransientDataAccessResourceException("Roster connection interrupted")))
                .thenReturn(Mono.empty());
        SubcontractorService service = new SubcontractorServiceImpl(repository, invitations);

        StepVerifier.create(service.addSubcontractor(REQUEST))
                .expectError(DuplicateSubcontractorEmailException.class)
                .verify();
    }

    @ParameterizedTest
    @EnumSource(value = InvitationStatus.class, names = { "SENT", "FAILED" })
    void aSavedSubcontractorStaysActiveRegardlessOfInvitationResult(InvitationStatus status) {
        String invitationId = status == InvitationStatus.SENT ? "inv_42" : null;
        when(repository.existsByEmail(REQUEST.email())).thenReturn(Mono.just(false));
        when(invitations.hasEmailInUse(REQUEST.email())).thenReturn(Mono.just(false));
        when(repository.save(any(Subcontractor.class))).thenAnswer(call -> {
            Subcontractor record = call.getArgument(0);
            return Mono.just(record.id() == null
                    ? new Subcontractor(42, record.fullName(), record.email(), record.phone(),
                            record.active(), null, record.invitationStatus(), null)
                    : record);
        });
        when(invitations.send(REQUEST.email(), 42)).thenReturn(invitationId != null
                ? Mono.just(invitationId)
                : Mono.error(new IllegalStateException("Clerk is unavailable")));
        var service = new SubcontractorServiceImpl(repository, invitations);

        StepVerifier.create(service.addSubcontractor(REQUEST))
                .assertNext(saved -> {
                    assertThat(saved.id()).isEqualTo(42);
                    assertThat(saved.active()).isTrue();
                    assertThat(saved.invitationStatus()).isEqualTo(status);
                    assertThat(saved.clerkInvitationId()).isEqualTo(invitationId);
                })
                .verifyComplete();
    }
}
