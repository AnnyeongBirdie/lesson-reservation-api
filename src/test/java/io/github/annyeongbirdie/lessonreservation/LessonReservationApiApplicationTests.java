package io.github.annyeongbirdie.lessonreservation;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LessonReservationApiApplicationTests {

	@Test
	void contextLoads() {
	}

}
