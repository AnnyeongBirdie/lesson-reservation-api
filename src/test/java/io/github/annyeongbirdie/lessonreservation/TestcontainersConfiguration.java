package io.github.annyeongbirdie.lessonreservation;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration { // 다른 패키지의 테스트에서도 쓰려고 public

	// airserver에 설치될 MySQL(8.4.x LTS)과 같은 버전으로 고정한다. "latest"는 쓰지 않는다.
	private static final String MYSQL_IMAGE = "mysql:8.4";

	@Bean
	@ServiceConnection
	MySQLContainer mysqlContainer() {
		return new MySQLContainer(DockerImageName.parse(MYSQL_IMAGE));
	}

}
