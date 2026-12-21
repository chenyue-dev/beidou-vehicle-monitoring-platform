package com.beidoufleet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class BeidouFleetApplication {

    public static void main(String[] args) {
        SpringApplication.run(BeidouFleetApplication.class, args);
    }
}
