package com.industria.monitor.dto.alerta;

import java.time.LocalDateTime;

import com.industria.monitor.model.Alerta;
import com.industria.monitor.model.enums.EstadoAlerta;
import com.industria.monitor.model.enums.TipoRegra;

/**
 * Representação de um alerta retornada pela API.
 *
 * @param id identificador do alerta
 * @param maquinaId identificador da máquina associada
 * @param tipoRegra regra que originou o alerta
 * @param estado estado atual do alerta
 * @param criadoEm instante em que o alerta foi criado
 * @param codigoResponsavel código do trabalhador responsável pela intervenção
 * @param nomeResponsavel nome do trabalhador responsável pela intervenção
 * @param observacoes observações da intervenção
 */
public record AlertaResponseDTO(
    Long id,
    Long maquinaId,
    TipoRegra tipoRegra,
    EstadoAlerta estado,
    LocalDateTime criadoEm,
    String codigoResponsavel,
    String nomeResponsavel,
    String observacoes
) {
	/**
	 * Cria uma representação sem dados da intervenção.
	 *
	 * @param id identificador do alerta
	 * @param maquinaId identificador da máquina associada
	 * @param tipoRegra regra que originou o alerta
	 * @param estado estado atual do alerta
	 * @param criadoEm instante em que o alerta foi criado
	 */
	public AlertaResponseDTO(
			Long id, Long maquinaId, TipoRegra tipoRegra, EstadoAlerta estado, LocalDateTime criadoEm) {
		this(id, maquinaId, tipoRegra, estado, criadoEm, null, null, null);
	}

	/**
	 * Constrói a representação da API a partir da entidade persistida.
	 *
	 * @param alerta entidade de origem
	 * @return representação do alerta
	 */
	public static AlertaResponseDTO fromEntity(Alerta alerta) {
	    return new AlertaResponseDTO(
	        alerta.getId(),
	        alerta.getMaquina().getId(),
	        alerta.getTipoRegra(),
	        alerta.getEstado(),
	        alerta.getCriadoEm(),
	        alerta.getResponsavel() == null ? null : alerta.getResponsavel().getCodigo(),
	        alerta.getResponsavel() == null ? null : alerta.getResponsavel().getNome(),
	        alerta.getObservacoes()
	    );
	}
}