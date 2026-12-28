package com.showpass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ShowpassApplication {

	public static void main(String[] args) {
		SpringApplication.run(ShowpassApplication.class, args);
	}
}