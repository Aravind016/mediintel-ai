package com.mediintel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MediIntelApplication {

    public static void main(String[] args) {
        SpringApplication.run(MediIntelApplication.class, args);
    }
}
