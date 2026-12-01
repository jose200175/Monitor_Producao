package com.industria.monitor.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Fornece o horário operacional compartilhado pelo cliente e pela API.
 *
  
 */
public final class HorarioAplicacao {

	public static final ZoneId FUSO_HORARIO = ZoneId.of("America/Sao_Paulo");

	private HorarioAplicacao() {
	}

	/**
	 * Obtém o horário local atual no fuso operacional da aplicação.
	 *
	 * @return data e hora atuais em {@code America/Sao_Paulo}
	 */
	public static LocalDateTime agora() {
		return LocalDateTime.now(FUSO_HORARIO);
	}

	/**
	 * Obtém a data atual no fuso operacional da aplicação.
	 *
	 * @return data atual em {@code America/Sao_Paulo}
	 */
	public static LocalDate hoje() {
		return LocalDate.now(FUSO_HORARIO);
	}
}
