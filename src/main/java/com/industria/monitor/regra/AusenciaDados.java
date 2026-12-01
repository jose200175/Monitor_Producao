package com.industria.monitor.regra;

import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

@Component
public final class AusenciaDados {

	public boolean ultrapassouLimite(
			LocalDateTime ultimaRecepcao,
			LocalDateTime agora,
			int limiteSegundos) {
		if (ultimaRecepcao == null || agora == null || limiteSegundos <= 0) {
			throw new IllegalArgumentException("Informe horários e um limite de ausência positivo.");
		}
		return Duration.between(ultimaRecepcao, agora)
				.compareTo(Duration.ofSeconds(limiteSegundos)) > 0;
	}
}
