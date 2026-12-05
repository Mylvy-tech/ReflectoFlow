package com.mylvy.reflectoflow.Clerk;

import com.clerk.backend_api.Clerk;
import org.springframework.stereotype.Service;

@Service
public class ClerkService {

    private final Clerk clerk;

    public ClerkService(Clerk clerk) {
        this.clerk = clerk;
    }

}
