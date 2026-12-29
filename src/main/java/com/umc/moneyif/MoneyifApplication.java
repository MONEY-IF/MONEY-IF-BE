package com.umc.moneyif;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
@SpringBootApplication
public class MoneyifApplication {

	public static void main(String[] args) {
		SpringApplication.run(MoneyifApplication.class, args);
	}

}
