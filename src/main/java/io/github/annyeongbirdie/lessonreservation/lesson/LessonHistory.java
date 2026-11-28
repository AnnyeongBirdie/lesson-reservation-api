package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * 수업 이력. 수업 상태가 바뀔 때 같은 트랜잭션에서 한 줄씩 쌓는다. 고치거나 지우지 않는다.
 * (엑셀 비고에 "8/16 강사쪽 취소, 8/23 노쇼"처럼 적던 기록을 대신한다)
 */
@Entity
public class LessonHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "lesson_id", nullable = false)
	private Lesson lesson;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private LessonAction action;

	@Column(length = 255)
	private String beforeValue;

	@Column(length = 255)
	private String afterValue;

	@Column(length = 255)
	private String memo;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	protected LessonHistory() {
	}

	public LessonHistory(Lesson lesson, LessonAction action, String beforeValue, String afterValue, String memo,
			LocalDateTime createdAt) {
		this.lesson = lesson;
		this.action = action;
		this.beforeValue = beforeValue;
		this.afterValue = afterValue;
		this.memo = memo;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public LessonAction getAction() {
		return action;
	}

	public String getBeforeValue() {
		return beforeValue;
	}

	public String getAfterValue() {
		return afterValue;
	}

	public String getMemo() {
		return memo;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

}
