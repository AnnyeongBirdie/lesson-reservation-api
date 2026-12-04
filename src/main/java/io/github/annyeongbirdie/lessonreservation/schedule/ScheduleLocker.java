package io.github.annyeongbirdie.lessonreservation.schedule;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예약·일정 변경·차단을 한 번에 하나씩 처리하게 만드는 잠금.
 *
 * 반드시 트랜잭션의 "맨 처음"에 부른다.
 * MySQL(REPEATABLE READ)은 트랜잭션의 첫 일반 SELECT 때 찍은 스냅샷만 계속 본다.
 * 잠금보다 먼저 읽으면, 잠금을 얻은 뒤에도 앞 요청이 저장한 수업을 못 보고 겹침 검사를 통과한다.
 */
@Component
public class ScheduleLocker implements ApplicationRunner {

	/** 강사가 한 명이라 잠금 행도 하나 */
	static final Long INSTRUCTOR_SCHEDULE = 1L;

	private final ScheduleLockRepository repository;

	public ScheduleLocker(ScheduleLockRepository repository) {
		this.repository = repository;
	}

	/** 앱이 시작할 때 잠금 행이 없으면 만든다. */
	@Override
	public void run(ApplicationArguments args) {
		if (!repository.existsById(INSTRUCTOR_SCHEDULE)) {
			repository.save(new ScheduleLock(INSTRUCTOR_SCHEDULE));
		}
	}

	/** 잠금은 트랜잭션이 끝날 때(커밋·롤백) 자동으로 풀린다. 그래서 트랜잭션 밖에서 부르면 오류로 막는다(MANDATORY). */
	@Transactional(propagation = Propagation.MANDATORY)
	public void lock() {
		repository.findForUpdate(INSTRUCTOR_SCHEDULE)
				.orElseThrow(() -> new IllegalStateException("일정 잠금 행이 없습니다"));
	}

}
