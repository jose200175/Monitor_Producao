package com.industria.monitor.dto.common;

import jakarta.validation.constraints.NotBlank;

/**
 * Identifica o trabalhador responsável por uma operação sensível.
 *
 * @param codigoTrabalhador código do trabalhador
 */
public record ResponsavelRequestDTO(
		@NotBlank(message = "Informe o código do trabalhador") String codigoTrabalhador) {
}
