package com.industria.monitor.dto.alerta;

import com.industria.monitor.model.enums.AcaoAlerta;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;

/**
 * Dados de uma intervenção aplicada a um alerta.
 *
 * @param acao ação solicitada
 * @param codigoTrabalhador código do trabalhador responsável
 * @param observacoes justificativa ou observações da intervenção
 */
public record AcaoAlertaRequestDTO(
		@NotNull AcaoAlerta acao,
		@NotBlank(message = "Informe o código do trabalhador responsável") String codigoTrabalhador,
		String observacoes) {
	/**
	 * Cria uma solicitação contendo somente a ação.
	 *
	 * @param acao ação solicitada
	 */
	public AcaoAlertaRequestDTO(AcaoAlerta acao) {
		this(acao, null, null);
	}
}
