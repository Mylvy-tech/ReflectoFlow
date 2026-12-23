package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import com.mylvy.reflectoflow.PresentationLayer.ClientQuote.ClientQuoteResponseModel;
import java.util.Set;
import reactor.core.publisher.Mono;

// US-18 (RFS-19): a signed-in Client opens their sent quote and approves it
public interface ClientQuoteService {

    // The quote, if it was sent and belongs to this Client
    Mono<ClientQuoteResponseModel> getQuote(int quoteId, String clientUserId);

    Mono<SiteAddress> installationAddressForAcceptedQuote(int quoteId, String clientUserId);

    Mono<Set<String>> verifiedEmails(String clientUserId);

    // Approves the quote and creates the installation job, both or neither
    Mono<ClientQuoteResponseModel> approve(int quoteId, String clientUserId);
}
