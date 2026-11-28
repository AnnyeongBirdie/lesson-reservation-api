package io.github.annyeongbirdie.lessonreservation.lesson;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/lessons")
public class LessonController {

	private final LessonService lessonService;

	public LessonController(LessonService lessonService) {
		this.lessonService = lessonService;
	}

	@PostMapping
	public ResponseEntity<LessonResponse> book(@Valid @RequestBody CreateLessonRequest request) {
		LessonResponse response = lessonService.book(request.enrollmentId(), request.startAt());
		return ResponseEntity.created(URI.create("/api/lessons/" + response.id())).body(response);
	}

	@GetMapping("/{id}")
	public LessonResponse get(@PathVariable Long id) {
		return lessonService.get(id);
	}

}
