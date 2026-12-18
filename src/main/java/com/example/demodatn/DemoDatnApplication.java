package com.example.demodatn;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

// Lớp xử lý chức năng: DemoDatnApplication
@EnableAsync
@SpringBootApplication
public class DemoDatnApplication {
    // Xử lý chức năng main
    public static void main(String[] args) {
        SpringApplication.run(DemoDatnApplication.class, args);
    }
}
