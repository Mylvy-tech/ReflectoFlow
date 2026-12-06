package com.mylvy.reflectoflow.support;

import com.mylvy.reflectoflow.BackendApplication;
import org.springframework.boot.SpringApplication;

public class BrowserTestApplication {
    public static void main(String[] args) {
        SpringApplication.from(BackendApplication::main)
                .with(SubcontractorTestConfiguration.class)
                .run(args);
    }
}
