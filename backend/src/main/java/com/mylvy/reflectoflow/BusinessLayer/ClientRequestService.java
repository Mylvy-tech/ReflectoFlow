package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.ClientRequest.ClientRequestResponseModel;
import reactor.core.publisher.Flux;

public interface ClientRequestService {

    // The requests sent from one of the Client's verified emails, newest first
    Flux<ClientRequestResponseModel> getMyRequests(String clientUserId);
}
