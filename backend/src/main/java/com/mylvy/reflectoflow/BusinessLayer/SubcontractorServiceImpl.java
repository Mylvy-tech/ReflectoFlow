package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.Clerk.ClerkInvitationClient;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    public Mono<Subcontractor> addSubcontractor(String fullName, String email, String phone) {
        return repository.save(Subcontractor.active(fullName, email, phone))
                .flatMap(this::sendInvitation);
    }

    @Override
    public Mono<String> send(String email, int subcontractorId) {
        return invitations.send(email, subcontractorId);
    }

    private Mono<Subcontractor> sendInvitation(Subcontractor saved) {
        return send(saved.email(), saved.id())
                .map(invitationId -> saved.withInvitation(InvitationStatus.SENT, invitationId))
                .onErrorResume(error -> {
                    log.warn("Sign-in invitation for Subcontractor {} failed ({})",
                            saved.id(), error.getClass().getSimpleName());
                    return Mono.just(saved.withInvitation(InvitationStatus.FAILED, null));
                })
                .flatMap(repository::save);
    }
}
