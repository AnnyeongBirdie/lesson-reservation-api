package io.github.annyeongbirdie.lessonreservation.student;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/**
 * 학생. 이번 주에는 아주 얇게: 표시 이름만 저장한다 (실명·연락처는 저장하지 않음).
 */
@Entity
public class Student {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 50)
	private String displayName;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	protected Student() {
	}

	public Student(String displayName, LocalDateTime createdAt) {
		this.displayName = displayName;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public String getDisplayName() {
		return displayName;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

}
