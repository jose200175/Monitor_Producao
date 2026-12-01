package com.industria.monitor.regra;

import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

/**
 * Avalia se o tempo desde a última recepção ultrapassou o limite de ausência.
 *
  
 */
@Component
public final class AusenciaDados {

	/**
	 * Verifica se o intervalo sem leituras excede estritamente o limite.
	 *
	 * @param ultimaRecepcao momento da última leitura recebida
	 * @param agora momento atual usado na avaliação
	 * @param limiteSegundos limite máximo sem dados
	 * @return {@code true} se o limite foi ultrapassado
	 * @throws IllegalArgumentException se um horário for nulo ou o limite não for positivo
	 */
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
