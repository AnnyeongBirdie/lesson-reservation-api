package io.github.annyeongbirdie.lessonreservation.slot;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;

/** 빈 시간 조회 (공개). 예: GET /api/slots?date=2026-12-03&lessonType=VIDEO_45 */
@RestController
public class SlotController {

	private final SlotService slotService;

	public SlotController(SlotService slotService) {
		this.slotService = slotService;
	}

	@GetMapping("/api/slots")
	public SlotResponse slots(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, @RequestParam LessonType lessonType) {
		return slotService.find(date, lessonType);
	}

}
