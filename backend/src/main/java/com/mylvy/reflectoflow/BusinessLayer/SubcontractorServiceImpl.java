package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkEmailInUseException;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.DuplicateSubcontractorEmailException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorEmailCheckUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class SubcontractorServiceImpl implements SubcontractorService {
    private static final Logger log = LoggerFactory.getLogger(SubcontractorServiceImpl.class);

    private final SubcontractorRepository repository;
    private final ClerkInvitationClient invitations;

    public SubcontractorServiceImpl(SubcontractorRepository repository, ClerkInvitationClient invitations) {
        this.repository = repository;
        this.invitations = invitations;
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
                    return repository.save(details.asNewActiveRecord())
                            .onErrorMap(DuplicateKeyException.class, DuplicateSubcontractorEmailException::new)
                            .flatMap(this::sendInvitation)
                            // Finish saving the invitation outcome if the Owner disconnects.
                            .cache();
                });
    }

    @Override
    public Mono<String> send(String email, int subcontractorId) {
        return invitations.send(email, subcontractorId);
    }

    private Mono<Subcontractor> sendInvitation(Subcontractor saved) {
        return send(saved.email(), saved.id())
                .map(invitationId -> saved.withInvitation(InvitationStatus.SENT, invitationId))
                .onErrorResume(error -> {
                    if (error instanceof ClerkEmailInUseException) {
                        return repository.deleteById(saved.id())
                                .onErrorResume(TransientDataAccessException.class,
                                        failure -> repository.deleteById(saved.id()))
                                .doOnError(failure -> log.warn("Could not remove conflicting Subcontractor {} ({})",
                                        saved.id(), failure.getClass().getSimpleName()))
                                .onErrorMap(SubcontractorEmailCheckUnavailableException::new)
                                .then(Mono.error(new DuplicateSubcontractorEmailException(error)));
                    }
                    log.warn("Sign-in invitation for Subcontractor {} failed ({})",
                            saved.id(), error.getClass().getSimpleName());
                    return Mono.just(saved.withInvitation(InvitationStatus.FAILED, null));
                })
                .flatMap(repository::save);
    }
}
