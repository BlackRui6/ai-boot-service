package com.example.bootai;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.example.bootai.mapper")
public class BootAiApplication {
    public static void main(String[] args) {
        SpringApplication.run(BootAiApplication.class, args);
    }
}
