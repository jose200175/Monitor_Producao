package com.industria.monitor.dto.configuracao;

import java.util.List;

import com.industria.monitor.configuracao.ConfiguracaoMaquina;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ConfiguracaoMonitoramentoDTO(
		@NotNull(message = "A janela de indicadores é obrigatória")
		@Min(value = 1, message = "A janela de indicadores deve ser maior que zero")
		Integer janelaIndicadoresSegundos,
		@Min(value = 1, message = "O limite de ausência deve ser maior que zero")
		Integer limiteAusenciaSegundos,
		List<@Valid ConfiguracaoMaquina> maquinas) {

	public ConfiguracaoMonitoramentoDTO(Integer janelaIndicadoresSegundos) {
		this(janelaIndicadoresSegundos, null, null);
	}
}
