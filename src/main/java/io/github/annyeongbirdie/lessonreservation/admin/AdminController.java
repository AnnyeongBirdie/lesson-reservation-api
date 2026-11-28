package io.github.annyeongbirdie.lessonreservation.admin;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.annyeongbirdie.lessonreservation.common.ApiException;
import io.github.annyeongbirdie.lessonreservation.common.ErrorCode;
import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
import io.github.annyeongbirdie.lessonreservation.enrollment.EnrollmentRepository;
import io.github.annyeongbirdie.lessonreservation.lesson.BookingTimePolicy;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;
import io.github.annyeongbirdie.lessonreservation.student.Student;
import io.github.annyeongbirdie.lessonreservation.student.StudentRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 마리(관리자)만 쓰는 API: 학생·수강 등록 만들기. 이번 주에는 경로로만 구분한다 (로그인 없음, 서버는 Tailscale 전용).
 * 로직이 단순해서 서비스 계층 없이 컨트롤러에서 바로 저장한다.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

	public record CreateStudentRequest(@NotBlank @Size(max = 50) String displayName) {
	}

	public record StudentResponse(Long id, String displayName) {
	}

	public record CreateEnrollmentRequest(@NotNull Long studentId, @NotNull LessonType lessonType,
			@NotNull @Positive Integer totalLessons) {
	}

	public record EnrollmentResponse(Long id, Long studentId, LessonType lessonType, int totalLessons) {
	}

	private final StudentRepository studentRepository;
	private final EnrollmentRepository enrollmentRepository;
	private final Clock clock;

	public AdminController(StudentRepository studentRepository, EnrollmentRepository enrollmentRepository, Clock clock) {
		this.studentRepository = studentRepository;
		this.enrollmentRepository = enrollmentRepository;
		this.clock = clock;
	}

	@PostMapping("/students")
	@Transactional
	public ResponseEntity<StudentResponse> createStudent(@Valid @RequestBody CreateStudentRequest request) {
		Student saved = studentRepository.save(new Student(request.displayName(), nowInSeoul()));
		return ResponseEntity.created(URI.create("/api/admin/students/" + saved.getId()))
				.body(new StudentResponse(saved.getId(), saved.getDisplayName()));
	}

	@PostMapping("/enrollments")
	@Transactional
	public ResponseEntity<EnrollmentResponse> createEnrollment(@Valid @RequestBody CreateEnrollmentRequest request) {
		Student student = studentRepository.findById(request.studentId())
				.orElseThrow(() -> new ApiException(ErrorCode.STUDENT_NOT_FOUND));
		Enrollment saved = enrollmentRepository.save(
				new Enrollment(student, request.lessonType(), request.totalLessons(), nowInSeoul()));
		return ResponseEntity.created(URI.create("/api/admin/enrollments/" + saved.getId()))
				.body(new EnrollmentResponse(saved.getId(), student.getId(), saved.getLessonType(), saved.getTotalLessons()));
	}

	private LocalDateTime nowInSeoul() {
		return LocalDateTime.ofInstant(clock.instant(), BookingTimePolicy.SEOUL);
	}

}
