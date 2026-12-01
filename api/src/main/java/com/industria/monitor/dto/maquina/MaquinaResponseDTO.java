package com.industria.monitor.dto.maquina;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.industria.monitor.model.Maquina;

/**
 * Representação de uma máquina e seus parâmetros operacionais.
 *
 * @param id identificador da máquina
 * @param nome nome da máquina
 * @param unidade unidade de produção
 * @param limiteMin limite mínimo de produção
 * @param intervaloSeg intervalo de referência em segundos
 * @param limiteSuperproducao limite opcional para alerta de superprodução
 * @param manutencaoProgramadaEm data prevista de manutenção
 * @param antecedenciaManutencaoDias antecedência do alerta de manutenção
 * @param codigoResponsavelEdicao código do trabalhador responsável pela última edição
 */
public record MaquinaResponseDTO(
    Long id,
    String nome,
    String unidade,
    BigDecimal limiteMin,
    BigDecimal intervaloSeg,
    BigDecimal limiteSuperproducao,
    LocalDate manutencaoProgramadaEm,
    Integer antecedenciaManutencaoDias,
    String codigoResponsavelEdicao
) {
	/**
	 * Cria uma representação com os parâmetros de manutenção padrão.
	 *
	 * @param id identificador da máquina
	 * @param nome nome da máquina
	 * @param unidade unidade de produção
	 * @param limiteMin limite mínimo de produção
	 * @param intervaloSeg intervalo de referência em segundos
	 */
	public MaquinaResponseDTO(
			Long id, String nome, String unidade, BigDecimal limiteMin, BigDecimal intervaloSeg) {
		this(id, nome, unidade, limiteMin, intervaloSeg, null, null, 7, null);
	}

	/**
	 * Constrói a representação da API a partir da entidade persistida.
	 *
	 * @param maquina entidade de origem
	 * @return representação da máquina
	 */
    public static MaquinaResponseDTO fromEntity(Maquina maquina) {
        return new MaquinaResponseDTO(
            maquina.getId(),
            maquina.getNome(),
            maquina.getUnidade(),
            maquina.getLimiteMin(),
            maquina.getIntervaloSeg(),
            maquina.getLimiteSuperproducao(),
            maquina.getManutencaoProgramadaEm(),
            maquina.getAntecedenciaManutencaoDias(),
            maquina.getResponsavelEdicao() == null ? null : maquina.getResponsavelEdicao().getCodigo()
        );
    }
}