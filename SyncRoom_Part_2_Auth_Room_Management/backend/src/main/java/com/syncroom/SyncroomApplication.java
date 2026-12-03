package com.syncroom;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SyncroomApplication {
    public static void main(String[] args) {
        SpringApplication.run(SyncroomApplication.class, args);
    }
}
