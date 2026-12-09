package com.mylvy.reflectoflow.PresentationLayer.Tracking;

import com.mylvy.reflectoflow.BusinessLayer.TrackingLinkService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

// Read-only and public: the secret token in the path is the only key (no account needed)
@RestController
@RequestMapping("/api/tracking")
public class TrackingController {

    private final TrackingLinkService trackingLinkService;

    public TrackingController(TrackingLinkService trackingLinkService) {
        this.trackingLinkService = trackingLinkService;
    }

    // 200 with the request, 404 for an unknown token, 410 for an expired one
    @GetMapping("/{token}")
    public Mono<TrackingResponseModel> getTrackedRequest(@PathVariable String token) {
        return trackingLinkService.getTrackedRequest(token);
    }
}
