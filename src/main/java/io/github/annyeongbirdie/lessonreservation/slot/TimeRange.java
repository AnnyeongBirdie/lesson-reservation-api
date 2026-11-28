package io.github.annyeongbirdie.lessonreservation.slot;

import java.time.LocalDateTime;

/** 서울 시간 구간 [start, end) */
public record TimeRange(LocalDateTime start, LocalDateTime end) {
}
