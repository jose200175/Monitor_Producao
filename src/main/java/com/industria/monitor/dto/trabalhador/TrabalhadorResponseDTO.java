package com.industria.monitor.dto.trabalhador;

import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.enums.PerfilTrabalhador;

public record TrabalhadorResponseDTO(
		Long id,
		String codigo,
		String nome,
		PerfilTrabalhador perfil,
		boolean ativo) {

	public static TrabalhadorResponseDTO fromEntity(Trabalhador trabalhador) {
		return new TrabalhadorResponseDTO(
				trabalhador.getId(),
				trabalhador.getCodigo(),
				trabalhador.getNome(),
				trabalhador.getPerfil(),
				trabalhador.isAtivo());
	}
}
