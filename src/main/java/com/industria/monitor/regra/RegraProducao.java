package com.industria.monitor.regra;

import java.math.BigDecimal;

import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.enums.TipoRegra;

public interface RegraProducao {

	TipoRegra tipoRegra();

	boolean violada(Maquina maquina, BigDecimal quantidade);
}
