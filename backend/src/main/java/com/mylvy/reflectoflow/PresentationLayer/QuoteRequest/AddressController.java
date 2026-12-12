package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.QuoteRequest.AddressService;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.dtos.AddressResponseDTO;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {
    private final AddressService addressService;
    public AddressController(AddressService addressService){
        this.addressService = addressService;
    }

    @GetMapping("/autocomplete")
    public Mono<List<AddressResponseDTO>> autocomplete(
            @RequestParam String text,
            @RequestParam(defaultValue = "fr") String lang)
    {
        if(text.trim().length()<3 || text.length() > 200){
            throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Invalid address search text");
    }
        if (!Set.of("fr","en").contains(lang)){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported language"
            );
        }
        return addressService.autocomplete(text.trim(), lang);
    }
}
