package io.github.annyeongbirdie.lessonreservation.slot;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.annyeongbirdie.lessonreservation.block.BlockedPeriodRepository;
import io.github.annyeongbirdie.lessonreservation.lesson.BookingTimePolicy;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonRepository;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonStatus;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;
import io.github.annyeongbirdie.lessonreservation.lesson.OverlapPolicy;

@Service
public class SlotService {

	private static final DateTimeFormatter SEOUL_ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

	private final LessonRepository lessonRepository;
	private final BlockedPeriodRepository blockRepository;
	private final Clock clock;

	public SlotService(LessonRepository lessonRepository, BlockedPeriodRepository blockRepository, Clock clock) {
		this.lessonRepository = lessonRepository;
		this.blockRepository = blockRepository;
		this.clock = clock;
	}

	/** 그날의 수업·차단을 한 번씩만 조회한 다음, 계산은 SlotPolicy가 한다. */
	@Transactional(readOnly = true)
	public SlotResponse find(LocalDate date, LessonType type) {
		LocalDateTime dayStart = date.atStartOfDay();
		LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();

		List<TimeRange> lessons = lessonRepository.findOverlapping(LessonStatus.BOOKED,
				dayStart.minus(OverlapPolicy.LESSON_BUFFER), dayEnd.plus(OverlapPolicy.LESSON_BUFFER)).stream()
				.map(lesson -> new TimeRange(lesson.getStartAt(), lesson.getEndAt()))
				.toList();
		List<TimeRange> blocks = blockRepository.findOverlapping(dayStart, dayEnd).stream()
				.map(block -> new TimeRange(block.getStartAt(), block.getEndAt()))
				.toList();

		List<String> starts = SlotPolicy.availableStarts(date, type, clock.instant(), lessons, blocks).stream()
				.map(start -> start.atZone(BookingTimePolicy.SEOUL).format(SEOUL_ISO))
				.toList();
		return new SlotResponse(date, type, starts);
	}

}
