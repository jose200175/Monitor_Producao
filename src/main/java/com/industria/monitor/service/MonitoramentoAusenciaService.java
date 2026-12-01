package com.industria.monitor.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.industria.monitor.configuracao.ConfiguracaoMonitoramentoRuntime;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.enums.TipoRegra;
import com.industria.monitor.regra.AusenciaDados;
import com.industria.monitor.repository.LeituraRepository;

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
