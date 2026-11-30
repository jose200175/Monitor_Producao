package com.industria.monitor.dto.common;

import jakarta.validation.constraints.NotBlank;

public record ResponsavelRequestDTO(
		@NotBlank(message = "Informe o código do trabalhador") String codigoTrabalhador) {
}
