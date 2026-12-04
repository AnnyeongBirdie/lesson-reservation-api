package io.github.annyeongbirdie.lessonreservation.block;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.annyeongbirdie.lessonreservation.common.ApiException;
import io.github.annyeongbirdie.lessonreservation.common.ErrorCode;
import io.github.annyeongbirdie.lessonreservation.lesson.BookingTimePolicy;
import io.github.annyeongbirdie.lessonreservation.lesson.CancelledBy;
import io.github.annyeongbirdie.lessonreservation.lesson.Lesson;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonRepository;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonResponse;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonService;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonStatus;
import io.github.annyeongbirdie.lessonreservation.schedule.ScheduleLocker;

@Service
public class BlockService {

	private final BlockedPeriodRepository blockRepository;
	private final LessonRepository lessonRepository;
	private final LessonService lessonService;
	private final ScheduleLocker scheduleLocker;
	private final Clock clock;

	public BlockService(BlockedPeriodRepository blockRepository, LessonRepository lessonRepository,
			LessonService lessonService, ScheduleLocker scheduleLocker, Clock clock) {
		this.blockRepository = blockRepository;
		this.lessonRepository = lessonRepository;
		this.lessonService = lessonService;
		this.scheduleLocker = scheduleLocker;
		this.clock = clock;
	}

	/**
	 * 차단 만들기. 겹치는 예약 수업(buffer 없이)이 있으면:
	 * (가) 기본: 409 + 겹치는 수업 목록. 아무것도 바뀌지 않는다.
	 * (나) cancelConflictingLessons=true: 수업을 모두 강사 사정으로 취소하고(차감 없음, 이력) 차단을 만든다.
	 *      한 트랜잭션이라 중간에 실패하면 차단도 취소도 모두 없던 일이 된다.
	 */
	@Transactional
	public BlockResponse create(CreateBlockRequest request) {
		scheduleLocker.lock(); // 반드시 첫 줄: 차단과 새 예약이 동시에 들어와도 하나씩 처리
		LocalDateTime start = request.startAt().atZoneSameInstant(BookingTimePolicy.SEOUL).toLocalDateTime();
		LocalDateTime end = request.endAt().atZoneSameInstant(BookingTimePolicy.SEOUL).toLocalDateTime();
		if (!start.isBefore(end)
				|| !BookingTimePolicy.isOnTenMinuteStep(start)
				|| !BookingTimePolicy.isOnTenMinuteStep(end)) {
			throw new ApiException(ErrorCode.INVALID_BLOCK_PERIOD);
		}

		List<Lesson> conflicts = lessonRepository.findOverlapping(LessonStatus.BOOKED, start, end);
		List<LessonResponse> cancelled = List.of();
		if (!conflicts.isEmpty()) {
			List<LessonResponse> conflictList = conflicts.stream().map(LessonResponse::from).toList();
			if (!request.shouldCancelConflictingLessons()) {
				throw new ApiException(ErrorCode.BLOCK_CONFLICTS_WITH_LESSONS, conflictList); // (가)
			}
			if (request.reason() == null || request.reason().isBlank()) {
				throw new ApiException(ErrorCode.BLOCK_REASON_REQUIRED);
			}
			// (나) 먼저 모두 취소할 수 있는지 확인한 다음에 바꾼다 → 일부만 취소되는 일을 미리 막는다
			LocalDateTime nowInSeoul = LocalDateTime.ofInstant(clock.instant(), BookingTimePolicy.SEOUL);
			List<LessonResponse> started = conflicts.stream()
					.filter(lesson -> !nowInSeoul.isBefore(lesson.getStartAt()))
					.map(LessonResponse::from).toList();
			if (!started.isEmpty()) {
				throw new ApiException(ErrorCode.LESSON_ALREADY_STARTED, started);
			}
			cancelled = conflicts.stream()
					.map(lesson -> lessonService.cancel(lesson.getId(), CancelledBy.TEACHER, request.reason()))
					.toList();
		}

		Instant now = clock.instant();
		BlockedPeriod saved = blockRepository.save(
				new BlockedPeriod(start, end, request.memo(), LocalDateTime.ofInstant(now, BookingTimePolicy.SEOUL)));
		return BlockResponse.from(saved, cancelled);
	}

	@Transactional(readOnly = true)
	public List<BlockResponse> list() {
		return blockRepository.findAllByOrderByStartAtAsc().stream()
				.map(block -> BlockResponse.from(block, List.of()))
				.toList();
	}

	@Transactional
	public void delete(Long id) {
		BlockedPeriod block = blockRepository.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.BLOCK_NOT_FOUND));
		blockRepository.delete(block);
	}

}
