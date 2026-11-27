package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.Duration;

/**
 * 수업 종류와 길이.
 */
public enum LessonType {

	VIDEO_45(Duration.ofMinutes(45)),
	PHONE_20(Duration.ofMinutes(20)),
	PHONE_30(Duration.ofMinutes(30));

	private final Duration duration;

	LessonType(Duration duration) {
		this.duration = duration;
	}

	public Duration duration() {
		return duration;
	}

}
