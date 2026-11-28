package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

	/**
	 * [from, to) 구간과 겹치는 수업. 구간 끝이 맞닿는 것은 겹침이 아니다.
	 * buffer는 호출하는 쪽에서 from, to를 넓혀서 넘긴다.
	 */
	@Query("""
			select l from Lesson l
			where l.status = :status
			  and l.startAt < :to
			  and l.endAt > :from
			""")
	List<Lesson> findOverlapping(
			@Param("status") LessonStatus status,
			@Param("from") LocalDateTime from,
			@Param("to") LocalDateTime to);

	/** 회차를 쓰고 있는 수업 수: 예약 중(BOOKED)이거나 이미 차감된 수업. */
	@Query("""
			select count(l) from Lesson l
			where l.enrollment.id = :enrollmentId
			  and (l.status = io.github.annyeongbirdie.lessonreservation.lesson.LessonStatus.BOOKED or l.charged = true)
			""")
	long countUsedLessons(@Param("enrollmentId") Long enrollmentId);

}
