package com.industria.monitor.regra;

import java.math.BigDecimal;

import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.enums.TipoRegra;

/**
 * Contrato polimórfico para regras que avaliam a quantidade produzida.
 *
  
 */
public interface RegraProducao {

	/**
	 * Identifica o tipo de alerta aberto quando a regra é violada.
	 *
	 * @return tipo de regra associado
	 */
	TipoRegra tipoRegra();

	/**
	 * Avalia a quantidade observada segundo os limites da máquina.
	 *
	 * @param maquina máquina monitorada
	 * @param quantidade quantidade agregada no período avaliado
	 * @return {@code true} quando a regra foi violada
	 */
	boolean violada(Maquina maquina, BigDecimal quantidade);
}
