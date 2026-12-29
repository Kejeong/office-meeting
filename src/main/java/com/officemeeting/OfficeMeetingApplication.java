package com.officemeeting;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OfficeMeetingApplication {

	public static void main(String[] args) {
		SpringApplication.run(OfficeMeetingApplication.class, args);
	}

}
