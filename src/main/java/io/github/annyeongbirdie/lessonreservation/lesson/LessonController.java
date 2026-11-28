package io.github.annyeongbirdie.lessonreservation.lesson;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
public class LessonController {

	private final LessonService lessonService;

	public LessonController(LessonService lessonService) {
		this.lessonService = lessonService;
	}

	@PostMapping("/api/lessons")
	public ResponseEntity<LessonResponse> book(@Valid @RequestBody CreateLessonRequest request) {
		LessonResponse response = lessonService.book(request.enrollmentId(), request.startAt());
		return ResponseEntity.created(URI.create("/api/lessons/" + response.id())).body(response);
	}

	@GetMapping("/api/lessons/{id}")
	public LessonResponse get(@PathVariable Long id) {
		return lessonService.get(id);
	}

	@PatchMapping("/api/lessons/{id}/cancel")
	public LessonResponse cancel(@PathVariable Long id, @Valid @RequestBody CancelLessonRequest request) {
		return lessonService.cancel(id, request.cancelledBy(), request.reason());
	}

	@PatchMapping("/api/lessons/{id}/reschedule")
	public LessonResponse reschedule(@PathVariable Long id, @Valid @RequestBody RescheduleLessonRequest request) {
		return lessonService.reschedule(id, request.startAt());
	}

	/** 완료 표시: 관리자만 */
	@PatchMapping("/api/admin/lessons/{id}/complete")
	public LessonResponse complete(@PathVariable Long id) {
		return lessonService.complete(id);
	}

	/** 무단 결석 표시: 관리자만 */
	@PatchMapping("/api/admin/lessons/{id}/no-show")
	public LessonResponse noShow(@PathVariable Long id) {
		return lessonService.markNoShow(id);
	}

	/** 마리만 보는 내부 기록 */
	@GetMapping("/api/admin/lessons/{id}/history")
	public List<LessonHistoryResponse> history(@PathVariable Long id) {
		return lessonService.history(id);
	}

}
