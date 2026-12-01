package com.industria.monitor.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.industria.monitor.configuracao.ConfiguracaoMonitoramentoRuntime;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.enums.TipoRegra;
import com.industria.monitor.regra.AusenciaDados;
import com.industria.monitor.repository.LeituraRepository;

/**
 * Detecta ausência de leituras e abre alertas conforme o limite configurado.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@Service
public class MonitoramentoAusenciaService {

	private final LeituraRepository leituraRepository;
	private final AlertaService alertaService;
	private final ConfiguracaoMonitoramentoRuntime configuracao;
	private final AusenciaDados regraAusencia;

	public MonitoramentoAusenciaService(
			LeituraRepository leituraRepository,
			AlertaService alertaService,
			ConfiguracaoMonitoramentoRuntime configuracao,
			AusenciaDados regraAusencia) {
		this.leituraRepository = leituraRepository;
		this.alertaService = alertaService;
		this.configuracao = configuracao;
		this.regraAusencia = regraAusencia;
	}

	/**
	 * Atualiza o estado de ausência de dados da máquina.
	 *
	 * @param maquina máquina monitorada
	 * @param agora instante usado como referência
	 * @return {@code true} quando o limite de ausência foi ultrapassado
	 */
	@Transactional
	public boolean atualizarEstado(Maquina maquina, LocalDateTime agora) {
		LocalDateTime ultimaRecepcao = leituraRepository
				.findTopByMaquinaIdOrderByCriadoEmDesc(maquina.getId())
				.map(leitura -> leitura.getCriadoEm())
				.orElse(maquina.getCriadoEm());
		boolean semDados = regraAusencia.ultrapassouLimite(
				ultimaRecepcao, agora, configuracao.getLimiteAusenciaSegundos());

		if (semDados) {
			alertaService.abrirSeNecessario(maquina, TipoRegra.AUSENCIA_DADOS);
		}
		return semDados;
	}
}
