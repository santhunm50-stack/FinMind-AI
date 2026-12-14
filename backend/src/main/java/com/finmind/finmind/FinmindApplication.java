package com.finmind.finmind;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FinmindApplication {
	

	public static void main(String[] args) {
		SpringApplication.run(FinmindApplication.class, args);
	}

}
