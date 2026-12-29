package com.officemeeting.support;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 이전 실행의 데이터가 남지 않도록, 앱이 켜질 때 테스트용 데이터베이스를 비우고 다시 만든다. */
@Configuration
class CleanTestDatabaseConfig {

	@Bean
	FlywayMigrationStrategy cleanThenMigrate() {
		return flyway -> {
			flyway.clean();
			flyway.migrate();
		};
	}

}
