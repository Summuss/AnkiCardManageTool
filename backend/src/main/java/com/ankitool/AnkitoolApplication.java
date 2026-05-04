package com.ankitool;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AnkitoolApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnkitoolApplication.class, args);
    }
}
