package com.industria.monitor.dto.configuracao;

import java.util.List;

import com.industria.monitor.configuracao.ConfiguracaoMaquina;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Configuração global de monitoramento e limites específicos das máquinas.
 *
 * @param janelaIndicadoresSegundos janela padrão usada nos indicadores
 * @param limiteAusenciaSegundos tempo sem leituras que gera alerta
 * @param maquinas limites e parâmetros definidos para as máquinas
 */
public record ConfiguracaoMonitoramentoDTO(
		@NotNull(message = "A janela de indicadores é obrigatória")
		@Min(value = 1, message = "A janela de indicadores deve ser maior que zero")
		Integer janelaIndicadoresSegundos,
		@Min(value = 1, message = "O limite de ausência deve ser maior que zero")
		Integer limiteAusenciaSegundos,
		List<@Valid ConfiguracaoMaquina> maquinas) {

	/**
	 * Cria uma configuração com a janela padrão e sem alterações adicionais.
	 *
	 * @param janelaIndicadoresSegundos janela padrão em segundos
	 */
	public ConfiguracaoMonitoramentoDTO(Integer janelaIndicadoresSegundos) {
		this(janelaIndicadoresSegundos, null, null);
	}
}
