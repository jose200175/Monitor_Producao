package com.industria.monitor.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

public final class HorarioAplicacao {

	public static final ZoneId FUSO_HORARIO = ZoneId.of("America/Sao_Paulo");

	private HorarioAplicacao() {
	}

	public static LocalDateTime agora() {
		return LocalDateTime.now(FUSO_HORARIO);
	}

	public static LocalDate hoje() {
		return LocalDate.now(FUSO_HORARIO);
	}
}
