package com.officemeeting;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest
class OfficeMeetingApplicationTests {

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private Flyway flyway;

	@Test
	@DisplayName("앱이 테스트용 PostgreSQL 17에 연결되고 Flyway가 적용된 상태로 켜진다")
	void startsWithTestDatabaseAndFlyway() {
		assertThat(query("select current_database()")).isEqualTo("office_meeting_test");
		assertThat(query("show server_version")).startsWith("17.");
		assertThat(flyway.info().pending()).isEmpty();
	}

	private String query(String sql) {
		return jdbcClient.sql(sql).query(String.class).single();
	}

}
