package com.servicenow.ticketassignment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import lombok.extern.slf4j.Slf4j;

@SpringBootApplication
@EnableScheduling
@Slf4j
public class TicketassignmentApplication {

	public static void main(String[] args) {

		SpringApplication.run(TicketassignmentApplication.class, args);
		log.info(
				"TrustStore = {}",
				System.getProperty("javax.net.ssl.trustStore"));
		//Above Truststore is not required on personal local m/c & ticket assignment is working fine

	}

}
