package com.industria.monitor.regra;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.enums.TipoRegra;

@Component
public final class LimiteMinimo implements RegraProducao {

	@Override
	public TipoRegra tipoRegra() {
		return TipoRegra.LIMITE_MINIMO;
	}

	@Override
	public boolean violada(Maquina maquina, BigDecimal quantidade) {
		return maquina != null && quantidade != null && maquina.getLimiteMin() != null
				&& quantidade.compareTo(maquina.getLimiteMin()) < 0;
	}
}
