package br.unisinos.ecogestao;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class EcogestaoApplication {

    public static void main(String[] args) {
        SpringApplication.run(EcogestaoApplication.class, args);
    }
}
