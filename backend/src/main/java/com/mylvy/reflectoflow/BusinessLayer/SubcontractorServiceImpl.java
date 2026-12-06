package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkEmailInUseException;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.DuplicateSubcontractorEmailException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorEmailCheckUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

@Service
public class SubcontractorServiceImpl implements SubcontractorService {
    private static final Logger log = LoggerFactory.getLogger(SubcontractorServiceImpl.class);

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
                    var addAndInvite = repository.save(details.asNewActiveRecord())
                            .onErrorMap(DuplicateKeyException.class, DuplicateSubcontractorEmailException::new)
                            .flatMap(this::sendAndDetermineInvitationOutcome);
                    // Keep the committed record if the separate invitation status write fails.
                    return transactions.transactional(addAndInvite)
                            .flatMap(this::saveInitialInvitationOutcome)
                            .cache();
                });
    }

    @Override
    public Mono<String> send(String email, int subcontractorId) {
        return invitations.send(email, subcontractorId);
    }

    private Mono<Subcontractor> sendAndDetermineInvitationOutcome(Subcontractor saved) {
        return send(saved.email(), saved.id())
                .map(invitationId -> saved.withInvitation(InvitationStatus.SENT, invitationId))
                .onErrorResume(error -> {
                    if (error instanceof ClerkEmailInUseException) {
                        return Mono.error(new DuplicateSubcontractorEmailException(error));
                    }
                    log.warn("Sign-in invitation for Subcontractor {} failed ({})",
                            saved.id(), error.getClass().getSimpleName());
                    return Mono.just(saved.withInvitation(InvitationStatus.FAILED, null));
                });
    }

    private Mono<Subcontractor> saveInitialInvitationOutcome(Subcontractor outcome) {
        var update = repository.findForInvitationUpdateById(outcome.id())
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
