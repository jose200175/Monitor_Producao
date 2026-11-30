package com.industria.monitor.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.industria.monitor.model.Maquina;

import jakarta.persistence.LockModeType;

public interface MaquinaRepository extends JpaRepository<Maquina, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Maquina m where m.id = :id")
	Optional<Maquina> buscarComLock(@Param("id") Long id);
}