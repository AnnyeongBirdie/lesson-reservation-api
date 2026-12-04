package io.github.annyeongbirdie.lessonreservation.schedule;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 일정 잠금용 행. 내용은 없고 "잠글 대상"으로만 쓴다.
 * 강사가 한 명이라 행도 하나다. 강사가 여러 명이 되면 강사마다 행을 하나씩 둔다.
 */
@Entity
@Table(name = "schedule_lock")
public class ScheduleLock {

	@Id
	private Long id;

	protected ScheduleLock() {
	}

	public ScheduleLock(Long id) {
		this.id = id;
	}

	public Long getId() {
		return id;
	}

}
