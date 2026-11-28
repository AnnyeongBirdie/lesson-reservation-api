package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.LocalDateTime;

import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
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
 * 수업 한 건. 시각은 모두 서울 시간.
 * 취소는 삭제하지 않고 상태만 바꾼다.
 */
@Entity
public class Lesson {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "enrollment_id", nullable = false)
	private Enrollment enrollment;

	@Column(nullable = false)
	private LocalDateTime startAt;

	@Column(nullable = false)
	private LocalDateTime endAt;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private LessonStatus status;

	/** 수강 횟수에서 차감했는가. 완료·무단 결석·마감 후 학생 취소면 true. */
	@Column(nullable = false)
	private boolean charged;

	@Enumerated(EnumType.STRING)
	@Column(length = 10)
	private CancelledBy cancelledBy;

	@Column(length = 255)
	private String cancelReason;

	/** 마감·30분 규칙 판단의 근거 (서울 시간) */
	private LocalDateTime cancelledAt;

	@Column(length = 255)
	private String memo;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	protected Lesson() {
	}

	/** 새 예약. 끝나는 시각은 등록의 수업 종류 길이로 계산한다. */
	public Lesson(Enrollment enrollment, LocalDateTime startAt, LocalDateTime createdAt) {
		this.enrollment = enrollment;
		this.startAt = startAt;
		this.endAt = startAt.plus(enrollment.getLessonType().duration());
		this.status = LessonStatus.BOOKED;
		this.charged = false;
		this.createdAt = createdAt;
	}

	/**
	 * 취소. 삭제하지 않고 상태만 바꾼다. 예약 상태(BOOKED)일 때만 가능.
	 * 차감 여부는 규칙(BookingTimePolicy)이 정해서 넘긴다.
	 */
	public void cancel(CancelledBy by, String reason, LocalDateTime at, boolean chargedOnCancel) {
		requireBooked();
		this.status = LessonStatus.CANCELLED;
		this.cancelledBy = by;
		this.cancelReason = reason;
		this.cancelledAt = at;
		this.charged = chargedOnCancel;
	}

	/** 완료 표시 (관리자). 수강 횟수에서 차감한다. */
	public void complete() {
		requireBooked();
		this.status = LessonStatus.COMPLETED;
		this.charged = true;
	}

	/** 무단 결석 표시 (관리자). 수강 횟수에서 차감한다. 나중에 소명하면 강사 재량 보강(지원 후 구현). */
	public void markNoShow() {
		requireBooked();
		this.status = LessonStatus.NO_SHOW;
		this.charged = true;
	}

	/** 일시 변경. 끝나는 시각은 수업 길이로 다시 계산한다. 차감 없음. */
	public void reschedule(LocalDateTime newStart) {
		requireBooked();
		this.startAt = newStart;
		this.endAt = newStart.plus(enrollment.getLessonType().duration());
	}

	private void requireBooked() {
		if (status != LessonStatus.BOOKED) {
			throw new IllegalStateException("예약 상태가 아닌 수업이다: " + status);
		}
	}

	public Long getId() {
		return id;
	}

	public Enrollment getEnrollment() {
		return enrollment;
	}

	public LocalDateTime getStartAt() {
		return startAt;
	}

	public LocalDateTime getEndAt() {
		return endAt;
	}

	public LessonStatus getStatus() {
		return status;
	}

	public boolean isCharged() {
		return charged;
	}

	public CancelledBy getCancelledBy() {
		return cancelledBy;
	}

	public String getCancelReason() {
		return cancelReason;
	}

	public LocalDateTime getCancelledAt() {
		return cancelledAt;
	}

	public String getMemo() {
		return memo;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

}
