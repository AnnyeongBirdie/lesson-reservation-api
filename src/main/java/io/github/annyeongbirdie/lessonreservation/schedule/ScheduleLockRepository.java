package io.github.annyeongbirdie.lessonreservation.schedule;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ScheduleLockRepository extends JpaRepository<ScheduleLock, Long> {

	/** SELECT ... FOR UPDATE: 다른 트랜잭션이 이 행을 잠그고 있으면 그 트랜잭션이 끝날 때까지 기다린다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from ScheduleLock s where s.id = :id")
	Optional<ScheduleLock> findForUpdate(@Param("id") Long id);

}
