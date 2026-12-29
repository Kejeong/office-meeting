package com.officemeeting;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OfficeMeetingApplication {

	public static void main(String[] args) {
		// 서버가 어느 시간대에서 돌아도 날짜와 시각을 한국 시간으로 판단한다
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
		SpringApplication.run(OfficeMeetingApplication.class, args);
	}

}
