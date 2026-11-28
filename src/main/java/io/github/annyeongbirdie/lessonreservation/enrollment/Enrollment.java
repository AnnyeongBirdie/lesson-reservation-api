package io.github.annyeongbirdie.lessonreservation.enrollment;

import java.time.LocalDateTime;

import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;
import io.github.annyeongbirdie.lessonreservation.student.Student;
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
 * 수강 등록 = 회차 묶음 하나 (예: 전화영어 20분 12회). 이번 주에는 얇게.
 * 남은 회차는 저장하지 않고 수업 상태에서 계산한다.
 */
@Entity
public class Enrollment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "student_id", nullable = false)
	private Student student;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private LessonType lessonType;

	@Column(nullable = false)
	private int totalLessons;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	protected Enrollment() {
	}

	public Enrollment(Student student, LessonType lessonType, int totalLessons, LocalDateTime createdAt) {
		this.student = student;
		this.lessonType = lessonType;
		this.totalLessons = totalLessons;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public Student getStudent() {
		return student;
	}

	public LessonType getLessonType() {
		return lessonType;
	}

	public int getTotalLessons() {
		return totalLessons;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

}
