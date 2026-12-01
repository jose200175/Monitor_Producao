package com.industria.monitor.importacao;

import java.util.List;

import com.industria.monitor.model.Leitura;

/**
 * Resultado da importação, separando objetos válidos de registros rejeitados.
 *
 * @param leiturasImportadas leituras convertidas para o domínio
 * @param linhasRejeitadas registros que não puderam ser convertidos
  
 */
public record ResultadoImportacao(
		List<Leitura> leiturasImportadas,
		List<LinhaRejeitada> linhasRejeitadas) {

	/**
	 * Retorna quantas leituras foram convertidas.
	 *
	 * @return quantidade de leituras importadas
	 */
	public int getQuantidadeImportada() {
		return leiturasImportadas.size();
	}

	/**
	 * Retorna quantos registros foram rejeitados.
	 *
	 * @return quantidade de registros rejeitados
	 */
	public int getQuantidadeRejeitada() {
		return linhasRejeitadas.size();
	}
}
