package com.industria.monitor.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.industria.monitor.model.VersaoSistema;

public interface VersaoSistemaRepository extends JpaRepository<VersaoSistema, Long> {
}
