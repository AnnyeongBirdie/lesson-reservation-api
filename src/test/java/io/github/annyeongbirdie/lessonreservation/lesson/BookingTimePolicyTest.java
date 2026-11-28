package io.github.annyeongbirdie.lessonreservation.lesson;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.TimeZone;
import java.time.DayOfWeek;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;

class BookingTimePolicyTest {

	/** 서울 시간으로 적은 시각을 Instant로 바꾼다. 테스트를 읽기 쉽게 하려는 도우미. */
	private static Instant seoul(int year, int month, int day, int hour, int minute, int second) {
		return LocalDateTime.of(year, month, day, hour, minute, second).atZone(BookingTimePolicy.SEOUL).toInstant();
	}

	// 예시 테스트 (AI 작성). 나머지는 마리가 아래 목록을 보고 같은 모양으로 쓴다.
	@Test
	@DisplayName("마감: 전날 18:00:00 정각은 허용한다")
	void deadline_atExactly1800_isAllowed() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0); // 수요일 10:00
		Instant now = seoul(2026, 11, 24, 18, 0, 0); // 화요일 18:00:00

		assertThat(BookingTimePolicy.isBeforeDeadline(lessonStart, now)).isTrue();
	}

	// TODO(마리): 아래 경우를 테스트로 쓰기. 날짜 참고: 2026-11-23 월, 11-25 수, 11-28 토, 11-29 일
	// [마감]
	//  - 전날 17:59:59 → 허용
	//  - 전날 18:00:01 → 거절
	//  - 월요일 수업의 마감은 일요일 18:00 (일요일 18:00:00 허용 / 18:00:01 거절)
	//  - 서버가 UTC여도 서울 기준으로 판단 (힌트: Instant.parse("2026-11-24T09:00:00Z")는 서울 18:00:00)
	// [10분 단위]
	//  - 09:00, 09:10 → 허용 / 09:05 → 거절 / 09:10:30 (초가 있음) → 거절
	// [평일]
	//  - 월, 금 → 허용 / 토, 일 → 거절
	// [시간대]
	//  - 09:00 시작 45분 → 허용
	//  - 12:15 시작 45분 (13:00 종료) → 허용 / 12:20 시작 45분 → 거절
	//  - 08:50 시작 → 거절 (시간대 시작 전)
	//  - 13:00 ~ 21:00 사이 시작 → 거절
	//  - 22:40 시작 20분 (23:00 종료) → 허용 / 22:40 시작 30분 → 거절
	//  - 23:00 시작 → 거절

	@Test
	@DisplayName("마감: 전날 17:59:59는 허용")
	void deadline_at175959_isAllowed() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0); // 수요일 10:00
		Instant now = seoul(2026, 11, 24, 17, 59, 59); // 화요일 17:59:59

		assertThat(BookingTimePolicy.isBeforeDeadline(lessonStart, now)).isTrue();
	}

	@Test
	@DisplayName("마감: 전날 18:00:01은 거절")
	void deadline_at180001_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0); // 수요일 10:00
		Instant now = seoul(2026, 11, 24, 18, 0, 1); // 화요일 18:00:01

		assertThat(BookingTimePolicy.isBeforeDeadline(lessonStart, now)).isFalse();
	}

	@Test
	@DisplayName("마감: 월요일 수업은 마감인 일요일 18:00 까지 허용")
	void deadline_mondayLesson_atSunday1800_isAllowed() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 30, 10, 0); // 월요일 10:00
		Instant now = seoul(2026, 11, 29, 18, 0, 0); // 일요일 18:00:00
		DayOfWeek dayOfWeek = lessonStart.getDayOfWeek();

		assertThat(dayOfWeek).isEqualTo(DayOfWeek.MONDAY);

		assertThat(BookingTimePolicy.isBeforeDeadline(lessonStart, now)).isTrue();
	}

	@Test
	@DisplayName("마감: 월요일 수업은 마감 이후인 일요일 18:00:01 거절")
	void deadline_mondayLesson_atSunday180001_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 30, 10, 0); // 월요일 10:00
		Instant now = seoul(2026, 11, 29, 18, 0, 1); // 일요일 18:00:01
		DayOfWeek dayOfWeek = lessonStart.getDayOfWeek();

		assertThat(dayOfWeek).isEqualTo(DayOfWeek.MONDAY);

		assertThat(BookingTimePolicy.isBeforeDeadline(lessonStart, now)).isFalse();
	}

	@Nested
	@DisplayName("UTC 서버 환경 테스트")
	class UtcServerEnvironment {

		private TimeZone originalTimeZone;

		@BeforeEach
		void setUtcTimeZone() {
			originalTimeZone = TimeZone.getDefault();
			TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		}

		@AfterEach
		void restoreTimeZone() {
			TimeZone.setDefault(originalTimeZone);
		}

		@Test
		@DisplayName("마감: 서버가 UTC여도 서울 기준으로 판단")
		void deadline_utcServer_isSeoulBased() {

			LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0); // 수요일 10:00
			Instant now = Instant.parse("2026-11-24T09:00:00Z"); // 화요일 서울 18:00:00

			assertThat(BookingTimePolicy.isBeforeDeadline(lessonStart, now)).isTrue();
		}

		@Test
		@DisplayName("마감: 서버가 UTC일 때 서울은 마감이 지났고 UTC는 마감 전인 경우 거절")
		void deadline_utcServer_seoulDeadlinePassed_isRejected() {
			LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0); // 수요일 10:00
			Instant now = Instant.parse("2026-11-24T09:00:01Z"); // 화요일 서울 18:00:01

			assertThat(BookingTimePolicy.isBeforeDeadline(lessonStart, now)).isFalse();
		}
	}

	@Test
	@DisplayName("10분 단위: 09:00, 09:10 허용")
	void tenMinuteStep_0900_0910_isAllowed() {
		LocalDateTime lessonStart1 = LocalDateTime.of(2026, 11, 25, 9, 0); // 수요일 09:00
		LocalDateTime lessonStart2 = LocalDateTime.of(2026, 11, 25, 9, 10); // 수요일 09:10

		assertThat(BookingTimePolicy.isOnTenMinuteStep(lessonStart1)).isTrue();
		assertThat(BookingTimePolicy.isOnTenMinuteStep(lessonStart2)).isTrue();
	}

	@Test
	@DisplayName("10분 단위: 09:05 거절")
	void tenMinuteStep_0905_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 9, 5); // 수요일 09:05

		assertThat(BookingTimePolicy.isOnTenMinuteStep(lessonStart)).isFalse();
	}

	@Test
	@DisplayName("10분 단위: 09:10:30 (초가 있음) 거절")
	void tenMinuteStep_091030_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 9, 10, 30); // 수요일 09:10:30

		assertThat(BookingTimePolicy.isOnTenMinuteStep(lessonStart)).isFalse();
	}

	@Test
	@DisplayName("평일: 월, 금 허용")
	void weekday_monFri_isAllowed() {
		assertThat(BookingTimePolicy.isWeekday(LocalDate.of(2026, 11, 23))).isTrue(); // 월요일 2026-11-23
		assertThat(BookingTimePolicy.isWeekday(LocalDate.of(2026, 11, 27))).isTrue(); // 금요일 2026-11-27
	}

	@Test
	@DisplayName("평일: 토, 일 거절")
	void weekday_satSun_isRejected() {
		assertThat(BookingTimePolicy.isWeekday(LocalDate.of(2026, 11, 28))).isFalse(); // 토요일 2026-11-28
		assertThat(BookingTimePolicy.isWeekday(LocalDate.of(2026, 11, 29))).isFalse(); // 일요일 2026-11-29
	}

	@Test
	@DisplayName("시간대: 09:00 시작 45분 허용")
	void bookingHours_0900_45min_isAllowed() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 9, 0); // 수요일 09:00
		LessonType lessonType = LessonType.VIDEO_45; // 45분 수업

		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, lessonType)).isTrue();
	}

	@Test
	@DisplayName("시간대: 12:15 시작 45분 (13:00 종료) 허용")
	void bookingHours_1215_45min_isAllowed() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 12, 15); // 수요일 12:15
		LocalDateTime lessonEnd = lessonStart.plusMinutes(45); // 13:00 종료
		LessonType lessonType = LessonType.VIDEO_45; // 45분 수업

		assertThat(lessonEnd.getHour()).isEqualTo(13);
		assertThat(lessonEnd.getMinute()).isEqualTo(0);
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, lessonType)).isTrue();
	}

	@Test
	@DisplayName("시간대: 12:20 시작 45분 (13:05 종료) 거절")
	void bookingHours_1220_45min_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 12, 20); // 수요일 12:20
		LocalDateTime lessonEnd = lessonStart.plusMinutes(45); // 13:05 종료
		LessonType lessonType = LessonType.VIDEO_45; // 45분 수업

		assertThat(lessonEnd.getHour()).isEqualTo(13);
		assertThat(lessonEnd.getMinute()).isEqualTo(5);
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, lessonType)).isFalse();
	}

	@Test
	@DisplayName("시간대: 08:50 시작 거절 (시간대 시작 전)")
	void bookingHours_0850_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 8, 50); // 수요일 08:50

		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.VIDEO_45)).isFalse();
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.PHONE_20)).isFalse();
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.PHONE_30)).isFalse();
	}

	@Test
	@DisplayName("시간대: 13:00 ~ 21:00 사이 시작 거절")
	void bookingHours_1300to2100_isRejected() {
		for (int hour = 13; hour < 21; hour++) {
			LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, hour, 0); // 수요일 hour:00
			assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.VIDEO_45)).isFalse();
		}

	}

	@Test
	@DisplayName("시간대: 21:00 시작 허용")
	void bookingHours_2100_isAllowed() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 21, 0); // 수요일 21:00

		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.VIDEO_45)).isTrue();
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.PHONE_20)).isTrue();
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.PHONE_30)).isTrue();
	}

	@Test
	@DisplayName("시간대: 20:50 시작 거절")
	void bookingHours_2050_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 20, 50); // 수요일 20:50

		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.VIDEO_45)).isFalse();
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.PHONE_20)).isFalse();
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.PHONE_30)).isFalse();
	}

	@Test
	@DisplayName("시간대: 22:40 시작 20분 (23:00 종료) 허용")
	void bookingHours_2240_20min_isAllowed() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 22, 40); // 수요일 22:40
		LocalDateTime lessonEnd = lessonStart.plusMinutes(20); // 23:00 종료
		LessonType lessonType = LessonType.PHONE_20; // 20분 수업

		assertThat(lessonEnd.getHour()).isEqualTo(23);
		assertThat(lessonEnd.getMinute()).isEqualTo(0);
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, lessonType)).isTrue();
	}

	@Test
	@DisplayName("시간대: 22:40 시작 30분 (23:10 종료) 거절")
	void bookingHours_2240_30min_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 22, 40); // 수요일 22:40
		LocalDateTime lessonEnd = lessonStart.plusMinutes(30); // 23:10 종료
		LessonType lessonType = LessonType.PHONE_30; // 30분 수업

		assertThat(lessonEnd.getHour()).isEqualTo(23);
		assertThat(lessonEnd.getMinute()).isEqualTo(10);
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, lessonType)).isFalse();
	}

	@Test
	@DisplayName("시간대: 23:50 시작 45분 (다음날 00:35 종료) 거절")
	void bookingHours_2350_45min_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 23, 50); // 수요일 23:50
		LocalDateTime lessonEnd = lessonStart.plusMinutes(45); // 다음날 00:35 종료
		LessonType lessonType = LessonType.VIDEO_45; // 45분 수업

		assertThat(lessonEnd.getHour()).isEqualTo(0);
		assertThat(lessonEnd.getMinute()).isEqualTo(35);
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, lessonType)).isFalse();
	}

	@Test
	@DisplayName("시간대: 23:00 시작 거절")
	void bookingHours_2300_isRejected() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 23, 0); // 수요일 23:00

		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.VIDEO_45)).isFalse();
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.PHONE_20)).isFalse();
		assertThat(BookingTimePolicy.fitsInBookingHours(lessonStart, LessonType.PHONE_30)).isFalse();
	}

	@Test
	@DisplayName("취소 차감: 학생이 마감 전(전날 17:59:59) 취소 → 차감 없음")
	void chargedOnCancel_studentBeforeDeadline_notCharged() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0); // 수요일 10:00

		assertThat(BookingTimePolicy.isChargedOnCancel(CancelledBy.STUDENT, lessonStart, seoul(2026, 11, 24, 17, 59, 59))).isFalse();
	}

	@Test
	@DisplayName("취소 차감: 학생이 마감 정각(전날 18:00:00) 취소 → 차감 없음")
	void chargedOnCancel_studentAtDeadline_notCharged() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0);

		assertThat(BookingTimePolicy.isChargedOnCancel(CancelledBy.STUDENT, lessonStart, seoul(2026, 11, 24, 18, 0, 0))).isFalse();
	}

	@Test
	@DisplayName("취소 차감: 학생이 마감 후(전날 18:00:01) 취소 → 차감")
	void chargedOnCancel_studentAfterDeadline_charged() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0);

		assertThat(BookingTimePolicy.isChargedOnCancel(CancelledBy.STUDENT, lessonStart, seoul(2026, 11, 24, 18, 0, 1))).isTrue();
	}

	@Test
	@DisplayName("취소 차감: 강사 사정 취소는 마감 후여도 차감 없음")
	void chargedOnCancel_teacherAfterDeadline_notCharged() {
		LocalDateTime lessonStart = LocalDateTime.of(2026, 11, 25, 10, 0);

		assertThat(BookingTimePolicy.isChargedOnCancel(CancelledBy.TEACHER, lessonStart, seoul(2026, 11, 25, 9, 0, 0))).isFalse();
	}

}
