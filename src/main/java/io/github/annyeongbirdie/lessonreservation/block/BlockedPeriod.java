package io.github.annyeongbirdie.lessonreservation.block;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/**
 * 예약 차단 시간. 마리의 개인 일정(이유)은 memo에만 두고 공개 API에는 내보내지 않는다.
 * 학생에게는 "예약할 수 없는 시간"으로만 보인다. 앞뒤 buffer는 없다 (필요하면 차단 시간을 넉넉히 잡는다).
 */
@Entity
public class BlockedPeriod {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private LocalDateTime startAt;

	@Column(nullable = false)
	private LocalDateTime endAt;

	/** 마리만 보는 메모. 공개 API에 절대 내보내지 않는다. */
	@Column(length = 255)
	private String memo;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	protected BlockedPeriod() {
	}

	public BlockedPeriod(LocalDateTime startAt, LocalDateTime endAt, String memo, LocalDateTime createdAt) {
		this.startAt = startAt;
		this.endAt = endAt;
		this.memo = memo;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public LocalDateTime getStartAt() {
		return startAt;
	}

	public LocalDateTime getEndAt() {
		return endAt;
	}

	public String getMemo() {
		return memo;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

}
