package com.nido.nido_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class NidoBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(NidoBackendApplication.class, args);
	}

}
