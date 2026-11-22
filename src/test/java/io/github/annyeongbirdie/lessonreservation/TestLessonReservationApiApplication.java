package io.github.annyeongbirdie.lessonreservation;

import org.springframework.boot.SpringApplication;

public class TestLessonReservationApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(LessonReservationApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
