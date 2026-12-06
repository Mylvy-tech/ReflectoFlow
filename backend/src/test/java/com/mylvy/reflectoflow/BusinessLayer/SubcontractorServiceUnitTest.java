package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkEmailInUseException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkInvitationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountCheckUnavailableException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;
import reactor.test.publisher.PublisherProbe;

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

    @Mock
    private TransactionalOperator transactions;

    @InjectMocks
    private SubcontractorServiceImpl service;

    @Test
    void repeatSignInUsesTheExistingLinkWithoutLookingUpClerk() {
        var linked = new Subcontractor(42, REQUEST.fullName(), REQUEST.email(), REQUEST.phone(),
                true, "user_42", InvitationStatus.SENT, "inv_42");
        when(repository.findByClerkUserId(linked.clerkUserId())).thenReturn(Mono.just(linked));

        StepVerifier.create(service.linkAccount(linked.clerkUserId()))
                .expectNext(linked)
                .verifyComplete();

        verify(invitations, never()).findSubcontractorIdentity(anyString());
    }

    @Test
    void unavailableClerkProfileLookupLeavesTheAccountUnlinked() {
        String clerkUserId = "user_42";
        when(repository.findByClerkUserId(clerkUserId)).thenReturn(Mono.empty());
        when(invitations.findSubcontractorIdentity(clerkUserId))
                .thenReturn(Mono.error(ClerkInvitationException.temporary("Clerk is unavailable")));

        StepVerifier.create(service.linkAccount(clerkUserId))
                .expectError(SubcontractorAccountCheckUnavailableException.class)
                .verify();

        verify(repository, never()).save(any(Subcontractor.class));
    }

    @Test
    void aFailedRosterSaveDoesNotSendAnInvitation() {
        wrapTheOperationWithoutADatabaseTransaction();
        var failure = new DataAccessResourceFailureException("Roster is unavailable");
        when(repository.existsByEmail(REQUEST.email())).thenReturn(Mono.just(false));
        when(invitations.hasEmailInUse(REQUEST.email())).thenReturn(Mono.just(false));
        when(repository.save(any(Subcontractor.class))).thenReturn(Mono.error(failure));
        StepVerifier.create(service.addSubcontractor(REQUEST))
                .expectErrorMatches(error -> error == failure)
                .verify();

        verify(invitations, never()).send(anyString(), anyInt());
    }

    @Test
    void theInvitationOutcomeIsSavedEvenIfTheOwnerDisconnects() {
        wrapTheOperationWithoutADatabaseTransaction();
        var saved = new Subcontractor(42, REQUEST.fullName(), REQUEST.email(), REQUEST.phone(),
                true, null, InvitationStatus.PENDING, null);
        var sent = saved.withInvitation(InvitationStatus.SENT, "inv_42");
        var statusWrite = PublisherProbe.of(Mono.just(sent));
        var clerkResult = Sinks.<String>one();
        when(repository.existsByEmail(REQUEST.email())).thenReturn(Mono.just(false));
        when(invitations.hasEmailInUse(REQUEST.email())).thenReturn(Mono.just(false));
        when(repository.save(REQUEST.asNewActiveRecord())).thenReturn(Mono.just(saved));
        when(invitations.send(REQUEST.email(), saved.id())).thenReturn(clerkResult.asMono());
        when(repository.findForUpdateById(saved.id())).thenReturn(Mono.just(saved));
        when(repository.save(sent)).thenReturn(statusWrite.mono());
        var request = service.addSubcontractor(REQUEST).subscribe();
        request.dispose();
        clerkResult.tryEmitValue("inv_42");

        statusWrite.assertWasSubscribed();
    }

    @ParameterizedTest
    @EnumSource(value = InvitationStatus.class, names = { "SENT", "FAILED" })
    void aSavedSubcontractorStaysActiveRegardlessOfInvitationResult(InvitationStatus status) {
        wrapTheOperationWithoutADatabaseTransaction();
        String invitationId = status == InvitationStatus.SENT ? "inv_42" : null;
        var savedRecord = new Subcontractor(42, REQUEST.fullName(), REQUEST.email(), REQUEST.phone(),
                true, null, InvitationStatus.PENDING, null);
        when(repository.existsByEmail(REQUEST.email())).thenReturn(Mono.just(false));
        when(invitations.hasEmailInUse(REQUEST.email())).thenReturn(Mono.just(false));
        when(repository.save(any(Subcontractor.class))).thenAnswer(call -> {
            Subcontractor record = call.getArgument(0);
            return Mono.just(record.id() == null ? savedRecord : record);
        });
        when(repository.findForUpdateById(savedRecord.id())).thenReturn(Mono.just(savedRecord));
        when(invitations.send(REQUEST.email(), 42)).thenReturn(invitationId != null
                ? Mono.just(invitationId)
                : Mono.error(new IllegalStateException("Clerk is unavailable")));
        StepVerifier.create(service.addSubcontractor(REQUEST))
                .assertNext(saved -> {
                    assertThat(saved.id()).isEqualTo(42);
                    assertThat(saved.active()).isTrue();
                    assertThat(saved.invitationStatus()).isEqualTo(status);
                    assertThat(saved.clerkInvitationId()).isEqualTo(invitationId);
                })
                .verifyComplete();
    }

    @Test
    void anInactiveSubcontractorCannotBeOpened() {
        var inactive = new Subcontractor(42, REQUEST.fullName(), REQUEST.email(), REQUEST.phone(),
                false, null, InvitationStatus.FAILED, null);
        when(repository.findById(inactive.id())).thenReturn(Mono.just(inactive));

        StepVerifier.create(service.getSubcontractor(inactive.id()))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void theRetryListIncludesPendingAndFailedInvitationsForActiveSubcontractors() {
        var pending = new Subcontractor(43, REQUEST.fullName(), "another@example.com", REQUEST.phone(),
                true, null, InvitationStatus.PENDING, null);
        var failed = new Subcontractor(42, REQUEST.fullName(), REQUEST.email(), REQUEST.phone(),
                true, null, InvitationStatus.FAILED, null);
        when(repository.findByActiveTrueAndInvitationStatusInOrderByIdDesc(
                List.of(InvitationStatus.FAILED, InvitationStatus.PENDING))).thenReturn(Flux.just(pending, failed));

        StepVerifier.create(service.listInvitationsToRetry())
                .expectNext(pending, failed)
                .verifyComplete();
    }

    @Test
    void aClerkConflictOnRetryRecoversAnInvitationThatBecameVisibleAfterTheFirstLookup() {
        wrapTheOperationWithoutADatabaseTransaction();
        var failed = new Subcontractor(42, REQUEST.fullName(), REQUEST.email(), REQUEST.phone(),
                true, null, InvitationStatus.FAILED, null);
        var sent = failed.withInvitation(InvitationStatus.SENT, "inv_42");
        when(repository.findForUpdateById(failed.id())).thenReturn(Mono.just(failed));
        when(invitations.findInvitationForSubcontractor(failed.email(), failed.id()))
                .thenReturn(Mono.empty())
                .thenReturn(Mono.just(sent.clerkInvitationId()));
        when(invitations.send(failed.email(), failed.id())).thenReturn(Mono.error(new ClerkEmailInUseException()));
        when(repository.save(sent)).thenReturn(Mono.just(sent));

        StepVerifier.create(service.retryInvitation(failed.id()))
                .expectNext(sent)
                .verifyComplete();
    }

    private void wrapTheOperationWithoutADatabaseTransaction() {
        when(transactions.transactional(ArgumentMatchers.<Mono<Subcontractor>>any()))
                .thenAnswer(call -> call.getArgument(0));
    }
}
