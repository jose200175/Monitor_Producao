package com.industria.monitor.dto.leitura;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.industria.monitor.model.Leitura;

/**
 * Representação de uma leitura de produção retornada pela API.
 *
 * @param id identificador da leitura
 * @param maquinaId identificador da máquina de origem
 * @param inicioIntervalo início do período medido
 * @param fimIntervalo fim do período medido
 * @param quantidade quantidade produzida no período
 * @param unidade unidade da quantidade
 * @param chaveEvento identificador de idempotência
 * @param criadoEm instante de cadastro
 * @param codigoResponsavelEdicao código do trabalhador responsável pela última edição
 */
public record LeituraResponseDTO(
    Long id,
    Long maquinaId,
    LocalDateTime inicioIntervalo,
    LocalDateTime fimIntervalo,
    BigDecimal quantidade,
    String unidade,
    String chaveEvento,
    LocalDateTime criadoEm,
    String codigoResponsavelEdicao
) {
	/**
	 * Cria uma representação sem código de responsável pela edição.
	 *
	 * @param id identificador da leitura
	 * @param maquinaId identificador da máquina de origem
	 * @param inicioIntervalo início do período medido
	 * @param fimIntervalo fim do período medido
	 * @param quantidade quantidade produzida
	 * @param unidade unidade da quantidade
	 * @param chaveEvento identificador de idempotência
	 * @param criadoEm instante de cadastro
	 */
	public LeituraResponseDTO(
			Long id,
			Long maquinaId,
			LocalDateTime inicioIntervalo,
			LocalDateTime fimIntervalo,
			BigDecimal quantidade,
			String unidade,
			String chaveEvento,
			LocalDateTime criadoEm) {
		this(id, maquinaId, inicioIntervalo, fimIntervalo, quantidade,
				unidade, chaveEvento, criadoEm, null);
	}

	/**
	 * Constrói a representação da API a partir da entidade persistida.
	 *
	 * @param leitura entidade de origem
	 * @return representação da leitura
	 */
    public static LeituraResponseDTO fromEntity(Leitura leitura) {
        return new LeituraResponseDTO(
            leitura.getId(),
            leitura.getMaquina().getId(),
            leitura.getInicioIntervalo(),
            leitura.getFimIntervalo(),
            leitura.getQuantidade(),
            leitura.getUnidade(),
            leitura.getChaveEvento(),
            leitura.getCriadoEm(),
            leitura.getResponsavelEdicao() == null ? null : leitura.getResponsavelEdicao().getCodigo()
        );
    }
}