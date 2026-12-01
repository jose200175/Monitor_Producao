package com.industria.monitor.regra;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.enums.TipoRegra;

/**
 * Regra que detecta produção acima do limite máximo configurado.
 *
  
 */
@Component
public final class Superproducao implements RegraProducao {

	@Override
	public TipoRegra tipoRegra() {
		return TipoRegra.SUPERPRODUCAO;
	}

	@Override
	public boolean violada(Maquina maquina, BigDecimal quantidade) {
		return maquina != null && quantidade != null && maquina.getLimiteSuperproducao() != null
				&& quantidade.compareTo(maquina.getLimiteSuperproducao()) > 0;
	}
}
