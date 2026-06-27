package com.ziprun;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class ZipRunApplication {
    public static void main(String[] args) {
        SpringApplication.run(ZipRunApplication.class, args);
    }
}
