package io.github.annyeongbirdie.lessonreservation;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 테스트용 "지금": 2026-12-01(화) 10:00 서울 = 01:00 UTC 로 고정.
 * 날짜가 지나도 테스트 결과가 바뀌지 않게 한다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FixedClockConfiguration {

	public static final Instant NOW = Instant.parse("2026-12-01T01:00:00Z");

	@Bean
	@Primary
	public Clock fixedClock() {
		return Clock.fixed(NOW, ZoneOffset.UTC);
	}

}
