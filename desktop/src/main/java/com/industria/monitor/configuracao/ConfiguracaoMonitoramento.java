package com.industria.monitor.configuracao;

import java.util.List;

/**
 * Snapshot das configurações operacionais persistidas em arquivo binário.
 *
 * @param janelaIndicadoresSegundos janela de agregação dos indicadores
 * @param limiteAusenciaSegundos tempo sem leituras que caracteriza ausência
 * @param maquinas configurações das máquinas abrangidas pelo snapshot
  
 */
public record ConfiguracaoMonitoramento(
		int janelaIndicadoresSegundos,
		int limiteAusenciaSegundos,
		List<ConfiguracaoMaquina> maquinas) {

	public static final int VERSAO_ATUAL = 2;

	/**
	 * Valida os limites e torna imutável a lista de máquinas recebida.
	 *
	 * @param janelaIndicadoresSegundos janela de agregação em segundos
	 * @param limiteAusenciaSegundos limite de ausência em segundos
	 * @param maquinas configurações de máquina; uma lista nula é tratada como vazia
	 * @throws IllegalArgumentException se algum limite não for positivo
	 */
	public ConfiguracaoMonitoramento {
		if (janelaIndicadoresSegundos <= 0) {
			throw new IllegalArgumentException("A janela de indicadores deve ser maior que zero.");
		}
		if (limiteAusenciaSegundos <= 0) {
			throw new IllegalArgumentException("O limite de ausência deve ser maior que zero.");
		}
		maquinas = maquinas == null ? List.of() : List.copyOf(maquinas);
	}
}
