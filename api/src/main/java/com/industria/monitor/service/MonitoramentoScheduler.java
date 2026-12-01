package com.industria.monitor.service;

import java.time.LocalDateTime;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.industria.monitor.repository.MaquinaRepository;
import com.industria.monitor.util.HorarioAplicacao;

/**
 * Agenda a verificação periódica de ausência de dados e limites de produção.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@Component
public class MonitoramentoScheduler {

	private final MaquinaRepository maquinaRepository;
	private final MonitoramentoAusenciaService ausenciaService;
	private final LeituraService leituraService;

	public MonitoramentoScheduler(
			MaquinaRepository maquinaRepository,
			MonitoramentoAusenciaService ausenciaService,
			LeituraService leituraService) {
		this.maquinaRepository = maquinaRepository;
		this.ausenciaService = ausenciaService;
		this.leituraService = leituraService;
	}

	/**
	 * Verifica todas as máquinas e reavalia alertas de monitoramento.
	 */
	@Scheduled(fixedDelay = 10000)
	public void verificarAusenciaDeDados() {
		LocalDateTime agora = HorarioAplicacao.agora();
		maquinaRepository.findAll().forEach(maquina -> {
			ausenciaService.atualizarEstado(maquina, agora);
			leituraService.verificarAlertasDeProducao(maquina.getId());
		});
	}
}
