package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.QuoteRequest.AddressService;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.dtos.AddressResponseDTO;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {
    private final AddressService addressService;
    public AddressController(AddressService addressService){
        this.addressService = addressService;
    }

    @PreAuthorize("isAnonymous() or hasRole('CLIENT')")
    @GetMapping("/autocomplete")
    public Mono<List<AddressResponseDTO>> autocomplete(
            @RequestParam(defaultValue = "") String text,
            @RequestParam(defaultValue = "fr") String lang) {
        if (text.trim().length() < 3 || text.length() > 200) {
            throw new RequestValidationException(Map.of("text", "address.autocomplete.text"));
        }
        if (!"fr".equals(lang) && !"en".equals(lang)) {
            throw new RequestValidationException(Map.of("lang", "address.autocomplete.lang"));
        }
        return addressService.autocomplete(text.trim(), lang);
    }
}
