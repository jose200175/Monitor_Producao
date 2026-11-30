package com.industria.monitor.dto.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AlterarIdRequestDTO(
		@NotNull(message = "Informe o novo ID") @Positive(message = "O ID deve ser positivo") Long novoId,
		@NotBlank(message = "Informe o código do trabalhador") String codigoTrabalhador) {
}
