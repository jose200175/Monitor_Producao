package com.industria.monitor.dto.versao;

import java.time.LocalDateTime;

import com.industria.monitor.model.VersaoSistema;

/**
 * Resumo de uma versão salva do sistema.
 *
 * @param id identificador da versão
 * @param descricao motivo da criação da versão
 * @param criadoEm instante em que a versão foi criada
 */
public record VersaoSistemaResponseDTO(Long id, String descricao, LocalDateTime criadoEm) {

	/**
	 * Constrói a representação da API a partir da entidade persistida.
	 *
	 * @param versao entidade de origem
	 * @return resumo da versão
	 */
	public static VersaoSistemaResponseDTO fromEntity(VersaoSistema versao) {
		return new VersaoSistemaResponseDTO(versao.getId(), versao.getDescricao(), versao.getCriadoEm());
	}
}
