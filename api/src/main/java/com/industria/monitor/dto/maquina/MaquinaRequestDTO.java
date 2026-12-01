package com.industria.monitor.dto.maquina;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Dados de entrada para cadastrar ou atualizar uma máquina e seus limites.
 *
 * @param nome nome da máquina
 * @param unidade unidade de produção
 * @param limiteMin limite mínimo de produção
 * @param intervaloSeg intervalo de referência em segundos
 * @param limiteSuperproducao limite opcional que dispara alerta de superprodução
 * @param manutencaoProgramadaEm data prevista de manutenção
 * @param antecedenciaManutencaoDias antecedência do alerta de manutenção
 * @param codigoResponsavelEdicao código do trabalhador responsável pela edição
 * @param novoId identificador novo opcional
 */
public record MaquinaRequestDTO(

    @NotBlank(message = "O nome da máquina é obrigatório")
    String nome,

    @NotBlank(message = "A unidade de produção é obrigatória")
    String unidade,

    @NotNull(message = "O limite mínimo é obrigatório")
    @DecimalMin(value = "0.0", inclusive = false)
    BigDecimal limiteMin,

    @Min(value = 1, message = "O intervalo deve ser maior que zero")
    BigDecimal intervaloSeg,

    @DecimalMin(value = "0.0", inclusive = false, message = "O limite de superprodução deve ser maior que zero")
    BigDecimal limiteSuperproducao,

    LocalDate manutencaoProgramadaEm,

    @Min(value = 0, message = "A antecedência da manutenção não pode ser negativa")
    Integer antecedenciaManutencaoDias,

    String codigoResponsavelEdicao,

    Long novoId

) {
	/**
	 * Cria uma solicitação básica com parâmetros de manutenção padrão.
	 *
	 * @param nome nome da máquina
	 * @param unidade unidade de produção
	 * @param limiteMin limite mínimo de produção
	 * @param intervaloSeg intervalo de referência em segundos
	 */
	public MaquinaRequestDTO(
			String nome,
			String unidade,
			BigDecimal limiteMin,
			BigDecimal intervaloSeg) {
		this(nome, unidade, limiteMin, intervaloSeg, null, null, 7, null, null);
	}

	/**
	 * Cria uma solicitação sem informar novo identificador.
	 *
	 * @param nome nome da máquina
	 * @param unidade unidade de produção
	 * @param limiteMin limite mínimo de produção
	 * @param intervaloSeg intervalo de referência em segundos
	 * @param limiteSuperproducao limite opcional de superprodução
	 * @param manutencaoProgramadaEm data de manutenção
	 * @param antecedenciaManutencaoDias antecedência do alerta de manutenção
	 * @param codigoResponsavelEdicao código do trabalhador responsável
	 */
	public MaquinaRequestDTO(
			String nome,
			String unidade,
			BigDecimal limiteMin,
			BigDecimal intervaloSeg,
			BigDecimal limiteSuperproducao,
			LocalDate manutencaoProgramadaEm,
			Integer antecedenciaManutencaoDias,
			String codigoResponsavelEdicao) {
		this(nome, unidade, limiteMin, intervaloSeg, limiteSuperproducao,
				manutencaoProgramadaEm, antecedenciaManutencaoDias, codigoResponsavelEdicao, null);
	}

	/**
	 * Cria uma solicitação sem informar responsável nem novo identificador.
	 *
	 * @param nome nome da máquina
	 * @param unidade unidade de produção
	 * @param limiteMin limite mínimo de produção
	 * @param intervaloSeg intervalo de referência em segundos
	 * @param limiteSuperproducao limite opcional de superprodução
	 * @param manutencaoProgramadaEm data de manutenção
	 * @param antecedenciaManutencaoDias antecedência do alerta de manutenção
	 */
	public MaquinaRequestDTO(
			String nome,
			String unidade,
			BigDecimal limiteMin,
			BigDecimal intervaloSeg,
			BigDecimal limiteSuperproducao,
			LocalDate manutencaoProgramadaEm,
			Integer antecedenciaManutencaoDias) {
		this(nome, unidade, limiteMin, intervaloSeg, limiteSuperproducao,
				manutencaoProgramadaEm, antecedenciaManutencaoDias, null, null);
	}
}