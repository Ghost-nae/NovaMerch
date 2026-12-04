package com.Nova.Merch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MerchApplication {

	public static void main(String[] args) {
		SpringApplication.run(MerchApplication.class, args);
	}

}
