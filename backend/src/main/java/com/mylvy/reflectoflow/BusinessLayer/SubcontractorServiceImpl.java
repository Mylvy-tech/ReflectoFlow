package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkEmailInUseException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkInvitationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.DuplicateSubcontractorEmailException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountCheckUnavailableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountLinkDeniedException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorEmailCheckUnavailableException;
import com.mylvy.reflectoflow.util.EntityModelUtil;
import io.r2dbc.spi.R2dbcException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class SubcontractorServiceImpl implements SubcontractorService {
    private static final Logger log = LoggerFactory.getLogger(SubcontractorServiceImpl.class);
    private static final int MAX_CLERK_USER_ID_LENGTH = 64;
    // PostgreSQL transaction rollback and raised exception codes with a known outcome.
    private static final Set<String> ROLLBACK_SQL_STATES = Set.of("40000", "40001", "40002", "40P01", "P0001");

    private final SubcontractorRepository repository;
    private final ClerkInvitationClient invitations;
    private final TransactionalOperator transactions;

    public SubcontractorServiceImpl(SubcontractorRepository repository, ClerkInvitationClient invitations,
                                    TransactionalOperator transactions) {
        this.repository = repository;
        this.invitations = invitations;
        this.transactions = transactions;
    }

    @Override
    public Mono<Subcontractor> addSubcontractor(Subcontractor details) {
        return repository.existsByEmail(details.email())
                .flatMap(exists -> exists ? Mono.just(true) : invitations.hasEmailInUse(details.email())
                        .onErrorMap(SubcontractorEmailCheckUnavailableException::new))
                .flatMap(exists -> {
                    if (exists) {
                        return Mono.error(new DuplicateSubcontractorEmailException());
                    }
                    return addAndInvite(details).cache();
                });
    }

    private Mono<Subcontractor> addAndInvite(Subcontractor details) {
        UUID attemptId = UUID.randomUUID();
        var outcome = new AtomicReference<Subcontractor>();
        var add = repository.save(details.asNewActiveRecord())
                .onErrorMap(DuplicateKeyException.class, DuplicateSubcontractorEmailException::new)
                .flatMap(saved -> sendAndDetermineInvitationOutcome(saved, attemptId))
                .doOnNext(outcome::set);
        return transactions.transactional(add)
                .onErrorResume(failure -> revokeAfterRollback(outcome.get(), attemptId, failure)
                        .then(Mono.error(failure)))
                .flatMap(this::saveInitialInvitationOutcome);
    }

    private Mono<Void> revokeAfterRollback(Subcontractor outcome, UUID attemptId, Throwable failure) {
        if (outcome == null) {
            return Mono.empty();
        }
        if (!isConfirmedRollback(failure)) {
            log.warn("Could not confirm the roster transaction for Subcontractor {} (attempt {}, invitation {})",
                    outcome.id(), attemptId, outcome.clerkInvitationId());
            return Mono.empty();
        }
        return invitations.revokePendingInvitation(outcome.email(), outcome.id(), attemptId,
                        outcome.clerkInvitationId())
                .doOnNext(revoked -> {
                    if (!revoked) {
                        log.warn("No pending invitation found for rolled-back Subcontractor {} (attempt {}, invitation {})",
                                outcome.id(), attemptId, outcome.clerkInvitationId());
                    }
                })
                .then()
                .onErrorResume(error -> {
                    log.warn("Could not revoke invitation for Subcontractor {} (attempt {}, invitation {}, {})",
                            outcome.id(), attemptId, outcome.clerkInvitationId(), error.getClass().getSimpleName());
                    return Mono.empty();
                });
    }

    private static boolean isConfirmedRollback(Throwable failure) {
        if (failure instanceof UnexpectedRollbackException) {
            return true;
        }
        if (failure instanceof DataAccessException dataError
                && dataError.getMostSpecificCause() instanceof R2dbcException databaseError) {
            String sqlState = databaseError.getSqlState();
            return sqlState != null && (sqlState.startsWith("23") || ROLLBACK_SQL_STATES.contains(sqlState));
        }
        return false;
    }

    @Override
    public Mono<Subcontractor> getSubcontractor(int id) {
        return requireActive(findSubcontractor(id));
    }

    @Override
    public Mono<Subcontractor> findSubcontractor(int id) {
        return repository.findById(id);
    }

    @Override
    public Flux<Subcontractor> findSubcontractors(List<Integer> ids) {
        return repository.findAllById(ids);
    }

    @Override
    public Mono<Subcontractor> getActiveLinkedSubcontractor(String clerkUserId) {
        return repository.findByClerkUserId(clerkUserId)
                .filter(Subcontractor::active)
                .switchIfEmpty(Mono.error(new SubcontractorAccountLinkDeniedException()));
    }

    @Override
    public Flux<Subcontractor> listInvitationsToRetry() {
        return repository.findByActiveTrueAndInvitationStatusInOrderByIdDesc(
                List.of(InvitationStatus.FAILED, InvitationStatus.PENDING));
    }

    @Override
    public Mono<Subcontractor> retryInvitation(int id) {
        var retry = requireActive(repository.findForUpdateById(id))
                .flatMap(this::recoverOrSendInvitation);
        return transactions.transactional(retry).cache();
    }

    @Override
    public Mono<Subcontractor> linkAccount(String clerkUserId) {
        if (clerkUserId == null || clerkUserId.isBlank() || clerkUserId.length() > MAX_CLERK_USER_ID_LENGTH) {
            return Mono.error(new SubcontractorAccountLinkDeniedException());
        }

        return repository.findByClerkUserId(clerkUserId)
                .switchIfEmpty(Mono.defer(() -> linkInvitedAccount(clerkUserId)))
                .filter(Subcontractor::active)
                .switchIfEmpty(Mono.error(new SubcontractorAccountLinkDeniedException()))
                .onErrorMap(DuplicateKeyException.class, error -> new SubcontractorAccountLinkDeniedException());
    }

    private Mono<Subcontractor> linkInvitedAccount(String clerkUserId) {
        return invitations.findSubcontractorIdentity(clerkUserId)
                .onErrorMap(ClerkInvitationException.class, SubcontractorAccountCheckUnavailableException::new)
                .flatMap(identity -> {
                    var link = repository.findForUpdateById(identity.subcontractorId())
                            .filter(Subcontractor::active)
                            .filter(record -> identity.verifiedEmails().stream()
                                    .map(EntityModelUtil::normalizeEmail)
                                    .anyMatch(record.email()::equals))
                            .flatMap(record -> linkIfAvailable(record, clerkUserId));
                    return transactions.transactional(link);
                });
    }

    private Mono<Subcontractor> linkIfAvailable(Subcontractor record, String clerkUserId) {
        if (record.clerkUserId() == null) {
            return repository.save(record.withClerkUserId(clerkUserId));
        }
        return clerkUserId.equals(record.clerkUserId()) ? Mono.just(record) : Mono.empty();
    }

    private static Mono<Subcontractor> requireActive(Mono<Subcontractor> record) {
        return record.filter(Subcontractor::active)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Subcontractor not found")));
    }

    private Mono<Subcontractor> sendAndDetermineInvitationOutcome(Subcontractor saved, UUID attemptId) {
        var delivery = invitations.send(saved.email(), saved.id(), attemptId)
                .onErrorMap(ClerkEmailInUseException.class, DuplicateSubcontractorEmailException::new);
        return determineInvitationOutcome(saved, delivery);
    }

    private Mono<Subcontractor> recoverOrSendInvitation(Subcontractor record) {
        if (record.invitationStatus() == InvitationStatus.SENT) {
            return Mono.just(record);
        }

        String email = record.email();
        int id = record.id();
        var delivery = invitations.findInvitationForSubcontractor(email, id)
                .switchIfEmpty(Mono.defer(() -> invitations.send(email, id))
                        .onErrorResume(ClerkEmailInUseException.class, conflict ->
                                invitations.findInvitationForSubcontractor(email, id)
                                        .switchIfEmpty(Mono.error(conflict))));
        return determineInvitationOutcome(record, delivery).flatMap(repository::save);
    }

    private Mono<Subcontractor> determineInvitationOutcome(Subcontractor saved, Mono<String> delivery) {
        return delivery
                .map(invitationId -> saved.withInvitation(InvitationStatus.SENT, invitationId))
                .onErrorResume(error -> !(error instanceof DuplicateSubcontractorEmailException), error -> {
                    log.warn("Sign-in invitation for Subcontractor {} failed ({})",
                            saved.id(), error.getClass().getSimpleName());
                    return Mono.just(saved.withInvitation(InvitationStatus.FAILED, null));
                });
    }

    private Mono<Subcontractor> saveInitialInvitationOutcome(Subcontractor outcome) {
        var update = repository.findForUpdateById(outcome.id())
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Subcontractor not found")))
                .flatMap(current -> current.invitationStatus() == InvitationStatus.PENDING
                        ? repository.save(current.withInvitation(outcome.invitationStatus(), outcome.clerkInvitationId()))
                        : Mono.just(current));

        return transactions.transactional(update)
                .onErrorResume(error -> error instanceof DataAccessException || error instanceof TransactionException,
                        error -> {
                            log.warn("Could not save invitation status for Subcontractor {} ({})",
                                    outcome.id(), error.getClass().getSimpleName());
                            return Mono.just(outcome.withInvitation(InvitationStatus.PENDING, null));
                        });
    }
}
