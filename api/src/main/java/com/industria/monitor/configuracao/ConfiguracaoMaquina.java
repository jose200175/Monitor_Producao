package com.industria.monitor.configuracao;

import java.math.BigDecimal;

/**
 * Limites e metadados de uma máquina incluídos em uma configuração exportada.
 *
 * @param maquinaId identificador da máquina no sistema
 * @param nome nome operacional da máquina
 * @param unidade unidade usada para representar a produção
 * @param limiteMinimo limite mínimo de produção
 * @param intervaloSegundos intervalo configurado em segundos
 * @param limiteSuperproducao limite máximo opcional para alertas de superprodução
  
 */
public record ConfiguracaoMaquina(
		Long maquinaId,
		String nome,
		String unidade,
		BigDecimal limiteMinimo,
		BigDecimal intervaloSegundos,
		BigDecimal limiteSuperproducao) {

	public ConfiguracaoMaquina(
			Long maquinaId,
			String nome,
			String unidade,
			BigDecimal limiteMinimo,
			BigDecimal intervaloSegundos) {
		this(maquinaId, nome, unidade, limiteMinimo, intervaloSegundos, null);
	}
}
