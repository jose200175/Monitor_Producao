package com.industria.monitor.dto.versao;

import java.time.LocalDateTime;

import com.industria.monitor.model.VersaoSistema;

public record VersaoSistemaResponseDTO(Long id, String descricao, LocalDateTime criadoEm) {

	public static VersaoSistemaResponseDTO fromEntity(VersaoSistema versao) {
		return new VersaoSistemaResponseDTO(versao.getId(), versao.getDescricao(), versao.getCriadoEm());
	}
}
