package com.industria.monitor.dto.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Solicitação de alteração de identificador com identificação do responsável.
 *
 * @param novoId identificador positivo desejado
 * @param codigoTrabalhador código do trabalhador responsável
 */
public record AlterarIdRequestDTO(
		@NotNull(message = "Informe o novo ID") @Positive(message = "O ID deve ser positivo") Long novoId,
		@NotBlank(message = "Informe o código do trabalhador") String codigoTrabalhador) {
}
