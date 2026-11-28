package io.github.annyeongbirdie.lessonreservation.block;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlockedPeriodRepository extends JpaRepository<BlockedPeriod, Long> {

	/** [from, to) 와 겹치는 차단 시간. 끝이 맞닿는 것은 겹침이 아니다. */
	@Query("""
			select b from BlockedPeriod b
			where b.startAt < :to
			  and b.endAt > :from
			""")
	List<BlockedPeriod> findOverlapping(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

	List<BlockedPeriod> findAllByOrderByStartAtAsc();

}
