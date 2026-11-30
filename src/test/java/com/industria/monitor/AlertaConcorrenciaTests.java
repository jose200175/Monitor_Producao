package com.industria.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.industria.monitor.model.Alerta;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.enums.EstadoAlerta;
import com.industria.monitor.model.enums.TipoRegra;
import com.industria.monitor.repository.AlertaRepository;
import com.industria.monitor.repository.MaquinaRepository;
import com.industria.monitor.service.AlertaService;

@SpringBootTest
class AlertaConcorrenciaTests {

	@Autowired
	private MaquinaRepository maquinaRepository;

	@Autowired
	private AlertaRepository alertaRepository;

	@Autowired
	private AlertaService alertaService;

	private Maquina maquina;

	@Test
	void aberturaConcorrenteGeraUmUnicoAlertaAtivo() throws Exception {
		maquina = new Maquina();
		maquina.setNome("Prensa concorrente");
		maquina.setUnidade("un");
		maquina.setLimiteMin(new BigDecimal("10"));
		maquina.setIntervaloSeg(new BigDecimal("60"));
		maquina = maquinaRepository.save(maquina);
		Maquina alvo = maquina;

		ExecutorService pool = Executors.newFixedThreadPool(8);
		CountDownLatch largada = new CountDownLatch(1);
		List<Future<?>> tarefas = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			tarefas.add(pool.submit(() -> {
				largada.await();
				alertaService.abrirSeNecessario(alvo, TipoRegra.SUPERPRODUCAO);
				return null;
			}));
		}
		largada.countDown();
		for (Future<?> tarefa : tarefas) {
			tarefa.get();
		}
		pool.shutdown();

		assertEquals(1, alertaRepository.findByMaquinaAndTipoRegraAndEstadoNot(
				alvo, TipoRegra.SUPERPRODUCAO, EstadoAlerta.RESOLVIDO).size());
	}

	@AfterEach
	void limpar() {
		if (maquina == null) {
			return;
		}
		List<Alerta> alertas = alertaRepository.findAll().stream()
				.filter(a -> a.getMaquina().getId().equals(maquina.getId()))
				.toList();
		alertaRepository.deleteAll(alertas);
		maquinaRepository.deleteById(maquina.getId());
	}
}