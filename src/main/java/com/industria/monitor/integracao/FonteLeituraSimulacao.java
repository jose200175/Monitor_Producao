package com.industria.monitor.integracao;

import java.util.List;
import java.util.Map;

import com.industria.monitor.simulacao.CenarioSimulacao;
import com.industria.monitor.simulacao.SimuladorMaquina;
import com.industria.monitor.dto.maquina.MaquinaResponseDTO;

public final class FonteLeituraSimulacao
		implements FonteLeitura<List<SimuladorMaquina.LeituraSimulada>> {

	private final SimuladorMaquina simulador;
	private final Map<CenarioSimulacao, MaquinaResponseDTO> maquinas;

	public FonteLeituraSimulacao(
			SimuladorMaquina simulador,
			Map<CenarioSimulacao, MaquinaResponseDTO> maquinas) {
		this.simulador = simulador;
		this.maquinas = Map.copyOf(maquinas);
	}

	@Override
	public List<SimuladorMaquina.LeituraSimulada> ler() {
		return simulador.gerarConjuntoDe100(maquinas);
	}
}
