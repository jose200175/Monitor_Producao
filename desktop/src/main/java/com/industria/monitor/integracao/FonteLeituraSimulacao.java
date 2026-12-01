package com.industria.monitor.integracao;

import java.util.List;
import java.util.Map;

import com.industria.monitor.simulacao.CenarioSimulacao;
import com.industria.monitor.simulacao.SimuladorMaquina;
import com.industria.monitor.dto.maquina.MaquinaResponseDTO;

/**
 * Adapta o simulador determinístico à interface comum de fontes de leitura.
 *
  
 */
public final class FonteLeituraSimulacao
		implements FonteLeitura<List<SimuladorMaquina.LeituraSimulada>> {

	private final SimuladorMaquina simulador;
	private final Map<CenarioSimulacao, MaquinaResponseDTO> maquinas;

	/**
	 * Cria uma fonte simulada para as máquinas associadas a cada cenário.
	 *
	 * @param simulador gerador dos registros sintéticos
	 * @param maquinas máquinas disponíveis para os cenários
	 */
	public FonteLeituraSimulacao(
			SimuladorMaquina simulador,
			Map<CenarioSimulacao, MaquinaResponseDTO> maquinas) {
		this.simulador = simulador;
		this.maquinas = Map.copyOf(maquinas);
	}

	/**
	 * Gera um conjunto reproduzível de leituras sintéticas.
	 *
	 * @return leituras distribuídas entre os cenários configurados
	 */
	@Override
	public List<SimuladorMaquina.LeituraSimulada> ler() {
		return simulador.gerarConjuntoDe100(maquinas);
	}
}
