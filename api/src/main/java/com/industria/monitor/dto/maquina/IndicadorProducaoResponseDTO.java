package com.industria.monitor.dto.maquina;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.industria.monitor.model.enums.StatusProducao;

/**
 * Indicadores de produção calculados para uma máquina e uma janela temporal.
 *
 * @param maquinaId identificador da máquina
 * @param inicioJanela início da janela avaliada
 * @param fimJanela fim da janela avaliada
 * @param quantidadeProduzida quantidade observada na janela
 * @param limiteMinimo limite mínimo proporcional à janela
 * @param unidade unidade de produção
 * @param status classificação da produção
 */
public record IndicadorProducaoResponseDTO(
		Long maquinaId,
		LocalDateTime inicioJanela,
		LocalDateTime fimJanela,
		BigDecimal quantidadeProduzida,
		BigDecimal limiteMinimo,
		String unidade,
		StatusProducao status
) {}
