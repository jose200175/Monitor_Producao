package com.industria.monitor.dto.trabalhador;

import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.enums.PerfilTrabalhador;

/**
 * Dados de trabalhador retornados pela API, sem informações da senha.
 *
 * @param id identificador interno
 * @param codigo código único do trabalhador
 * @param nome nome de exibição
 * @param perfil perfil de acesso
 * @param ativo indica se a conta está ativa
 */
public record TrabalhadorResponseDTO(
		Long id,
		String codigo,
		String nome,
		PerfilTrabalhador perfil,
		boolean ativo) {

	/**
	 * Constrói a representação pública a partir da entidade persistida.
	 *
	 * @param trabalhador entidade de origem
	 * @return representação sem a senha
	 */
	public static TrabalhadorResponseDTO fromEntity(Trabalhador trabalhador) {
		return new TrabalhadorResponseDTO(
				trabalhador.getId(),
				trabalhador.getCodigo(),
				trabalhador.getNome(),
				trabalhador.getPerfil(),
				trabalhador.isAtivo());
	}
}
