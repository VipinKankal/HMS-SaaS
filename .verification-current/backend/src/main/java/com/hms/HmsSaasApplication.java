package com.hms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class HmsSaasApplication {

    // Spring owns the context and closes it through its shutdown hook.
    public static void main(String[] args) {
        SpringApplication.run(HmsSaasApplication.class, args);
    }
}
