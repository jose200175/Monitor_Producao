package com.industria.monitor.dto.trabalhador;

import com.industria.monitor.model.enums.PerfilTrabalhador;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TrabalhadorRequestDTO(
		@NotBlank @Size(max = 40) @Pattern(regexp = "^[^:]+$") String codigo,
		@NotBlank @Size(max = 120) String nome,
		String senha,
		@NotNull PerfilTrabalhador perfil,
		Boolean ativo) {}
