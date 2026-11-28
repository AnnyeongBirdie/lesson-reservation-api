package io.github.annyeongbirdie.lessonreservation.common;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * "지금"을 주입받게 한다. 코드에서 Instant.now()를 직접 부르지 않으면 테스트에서 시각을 고정할 수 있다.
 */
@Configuration
public class ClockConfig {

	@Bean
	public Clock clock() {
		return Clock.systemUTC(); // 시간대 없는 순간만 제공. 서울 변환은 규칙 코드가 한다.
	}

}
