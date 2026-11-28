package io.github.annyeongbirdie.lessonreservation.lesson;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonHistoryRepository extends JpaRepository<LessonHistory, Long> {

	/** 메서드 이름 규칙으로 만든 조회: lesson.id가 같은 이력을 id 순서(쌓인 순서)로. */
	List<LessonHistory> findByLessonIdOrderByIdAsc(Long lessonId);

}
