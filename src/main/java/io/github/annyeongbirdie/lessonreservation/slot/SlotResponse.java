package io.github.annyeongbirdie.lessonreservation.slot;

import java.time.LocalDate;
import java.util.List;

import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;

/** 공개 응답. 예약할 수 있는 시작 시각만 준다. 왜 빠졌는지(수업, 차단 이유)는 알리지 않는다. */
public record SlotResponse(LocalDate date, LessonType lessonType, List<String> availableStarts) {
}
