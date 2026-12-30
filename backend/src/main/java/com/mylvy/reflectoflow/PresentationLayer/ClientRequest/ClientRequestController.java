package com.mylvy.reflectoflow.PresentationLayer.ClientRequest;

import com.mylvy.reflectoflow.BusinessLayer.ClientRequestService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

// US-11 (RFS-27): the signed-in Client's quote requests, also those sent before the account existed
@RestController
@RequestMapping("/api/client/requests")
@PreAuthorize("hasRole('CLIENT')")
public class ClientRequestController {

    private final ClientRequestService clientRequestService;

    public ClientRequestController(ClientRequestService clientRequestService) {
        this.clientRequestService = clientRequestService;
    }

    @GetMapping
    public Flux<ClientRequestResponseModel> getMyRequests(@AuthenticationPrincipal Jwt jwt) {
        return clientRequestService.getMyRequests(jwt.getSubject());
    }
}
