package com.industria.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.industria.monitor.dto.leitura.LeituraRequestDTO;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.repository.LeituraRepository;
import com.industria.monitor.repository.MaquinaRepository;
import com.industria.monitor.service.LeituraService;

@SpringBootTest
@Transactional
class PeriodoLeiturasTests {

	@Autowired
	private MaquinaRepository maquinaRepository;

	@Autowired
	private LeituraRepository leituraRepository;

	@Autowired
	private LeituraService leituraService;

	@Test
	void indicadoresEHistoricoRespeitamPeriodoSolicitado() {
		Maquina maquina = new Maquina();
		maquina.setNome("Máquina histórica");
		maquina.setUnidade("un");
		maquina.setLimiteMin(BigDecimal.ONE);
		maquina.setIntervaloSeg(BigDecimal.valueOf(60));
		maquina = maquinaRepository.saveAndFlush(maquina);

		LocalDateTime inicio = LocalDateTime.now().minusMinutes(10);
		leituraService.cadastrarLeitura(new LeituraRequestDTO(
				maquina.getId(), inicio, inicio.plusMinutes(1), BigDecimal.TEN, "un"));

		var anual = leituraService.buscarIndicadores(maquina.getId(), 3_600);
		var minuto = leituraService.buscarIndicadores(maquina.getId(), 60);
		List<?> leiturasRecentes = leituraService.findByMaquinaId(maquina.getId(), 60);
		List<?> leiturasDaHora = leituraService.findByMaquinaId(maquina.getId(), 3_600);

		assertEquals(0, anual.quantidadeProduzida().compareTo(BigDecimal.TEN));
		assertEquals(0, anual.limiteMinimo().compareTo(BigDecimal.valueOf(60)));
		assertEquals(0, minuto.quantidadeProduzida().compareTo(BigDecimal.ZERO));
		assertEquals(0, minuto.limiteMinimo().compareTo(BigDecimal.ONE));
		assertEquals(0, leiturasRecentes.size());
		assertEquals(1, leiturasDaHora.size());
	}
}
