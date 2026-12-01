package com.industria.monitor.dto.leitura;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Dados de entrada para cadastrar ou atualizar uma leitura de produção.
 *
 * @param maquinaId identificador da máquina de origem
 * @param inicioIntervalo início do período medido
 * @param fimIntervalo fim do período medido
 * @param quantidade quantidade produzida no período
 * @param unidade unidade da quantidade
 * @param chaveEvento identificador de idempotência opcional
 * @param codigoResponsavelEdicao código do trabalhador responsável pela edição
 * @param novoId identificador novo opcional para a leitura
 */
public record LeituraRequestDTO(
	    Long maquinaId,
	   	LocalDateTime inicioIntervalo,
	    LocalDateTime fimIntervalo,
	    BigDecimal quantidade,
	    String unidade,
	    String chaveEvento,
	    String codigoResponsavelEdicao,
	    Long novoId
) {
	/**
	 * Cria uma solicitação sem informar responsável nem novo identificador.
	 *
	 * @param maquinaId identificador da máquina de origem
	 * @param inicioIntervalo início do período medido
	 * @param fimIntervalo fim do período medido
	 * @param quantidade quantidade produzida no período
	 * @param unidade unidade da quantidade
	 * @param chaveEvento identificador de idempotência opcional
	 */
	public LeituraRequestDTO(
			Long maquinaId,
			LocalDateTime inicioIntervalo,
			LocalDateTime fimIntervalo,
			BigDecimal quantidade,
			String unidade,
			String chaveEvento) {
		this(maquinaId, inicioIntervalo, fimIntervalo, quantidade, unidade, chaveEvento, null, null);
	}

	/**
	 * Cria uma solicitação sem informar novo identificador.
	 *
	 * @param maquinaId identificador da máquina de origem
	 * @param inicioIntervalo início do período medido
	 * @param fimIntervalo fim do período medido
	 * @param quantidade quantidade produzida no período
	 * @param unidade unidade da quantidade
	 * @param chaveEvento identificador de idempotência opcional
	 * @param codigoResponsavelEdicao código do trabalhador responsável pela edição
	 */
	public LeituraRequestDTO(
			Long maquinaId,
			LocalDateTime inicioIntervalo,
			LocalDateTime fimIntervalo,
			BigDecimal quantidade,
			String unidade,
			String chaveEvento,
			String codigoResponsavelEdicao) {
		this(maquinaId, inicioIntervalo, fimIntervalo, quantidade, unidade, chaveEvento,
				codigoResponsavelEdicao, null);
	}

	/**
	 * Cria uma solicitação mínima sem chave de evento ou dados de edição.
	 *
	 * @param maquinaId identificador da máquina de origem
	 * @param inicioIntervalo início do período medido
	 * @param fimIntervalo fim do período medido
	 * @param quantidade quantidade produzida no período
	 * @param unidade unidade da quantidade
	 */
	public LeituraRequestDTO(
			Long maquinaId,
			LocalDateTime inicioIntervalo,
			LocalDateTime fimIntervalo,
			BigDecimal quantidade,
			String unidade) {
		this(maquinaId, inicioIntervalo, fimIntervalo, quantidade, unidade, null, null, null);
	}
}