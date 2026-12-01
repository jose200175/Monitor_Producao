package com.industria.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.industria.monitor.dto.leitura.LeituraRequestDTO;
import com.industria.monitor.dto.maquina.MaquinaRequestDTO;
import com.industria.monitor.configuracao.ConfiguracaoMonitoramentoRuntime;
import com.industria.monitor.model.Alerta;
import com.industria.monitor.model.Leitura;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.enums.EstadoAlerta;
import com.industria.monitor.model.enums.TipoRegra;
import com.industria.monitor.repository.AlertaRepository;
import com.industria.monitor.repository.LeituraRepository;
import com.industria.monitor.repository.MaquinaRepository;
import com.industria.monitor.repository.TrabalhadorRepository;
import com.industria.monitor.repository.VersaoSistemaRepository;
import com.industria.monitor.service.AlertaService;
import com.industria.monitor.service.LeituraService;
import com.industria.monitor.service.MaquinaService;
import com.industria.monitor.service.VersaoSistemaService;

@SpringBootTest
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CrudVersoesTests {

	private static final String CODIGO_TRABALHADOR = "ADMIN-CRUD-TESTE";

	@Autowired
	private MaquinaRepository maquinaRepository;

	@Autowired
	private LeituraRepository leituraRepository;

	@Autowired
	private AlertaRepository alertaRepository;

	@Autowired
	private TrabalhadorRepository trabalhadorRepository;

	@Autowired
	private VersaoSistemaRepository versaoRepository;

	@Autowired
	private MaquinaService maquinaService;

	@Autowired
	private LeituraService leituraService;

	@Autowired
	private AlertaService alertaService;

	@Autowired
	private VersaoSistemaService versaoService;

	@Autowired
	private ConfiguracaoMonitoramentoRuntime configuracao;

	@BeforeEach
	void criarTrabalhadorAutorizado() {
		configuracao.setJanelaIndicadoresSegundos(60);
		configuracao.setLimiteAusenciaSegundos(60);
		if (!trabalhadorRepository.findByCodigo(CODIGO_TRABALHADOR).isPresent()) {
			Trabalhador trabalhador = new Trabalhador();
			trabalhador.setCodigo(CODIGO_TRABALHADOR);
			trabalhador.setNome("Administrador de teste CRUD");
			trabalhadorRepository.save(trabalhador);
		}
	}

	@Test
	void alteraIdsComValidacaoEAtualizaVinculosDaMaquina() {
		Maquina maquina = criarMaquina("Máquina com IDs");
		LocalDateTime inicio = LocalDateTime.now().minusMinutes(1);
		var leitura = leituraService.cadastrarLeitura(new LeituraRequestDTO(
				maquina.getId(), inicio, inicio.plusSeconds(30), BigDecimal.TEN, "un"));
		alertaService.abrirSeNecessario(maquina, TipoRegra.LIMITE_MINIMO);
		Alerta alerta = alertaRepository.findAll().get(0);

		var maquinaAtualizada = maquinaService.alterarId(
				maquina.getId(), 5000L, CODIGO_TRABALHADOR);
		var leituraAtualizada = leituraService.alterarId(
				leitura.id(), 6000L, CODIGO_TRABALHADOR);
		Maquina novaMaquina = criarMaquina("Máquina após troca de ID");
		var novaLeitura = leituraService.cadastrarLeitura(new LeituraRequestDTO(
				5000L, inicio.plusMinutes(1), inicio.plusMinutes(1).plusSeconds(30), BigDecimal.TEN, "un"));

		assertEquals(5000L, maquinaAtualizada.id());
		assertEquals(6000L, leituraAtualizada.id());
		assertEquals(5000L, leituraAtualizada.maquinaId());
		assertTrue(novaMaquina.getId() > 5000L);
		assertTrue(novaLeitura.id() > 6000L);
		assertEquals(5000L, alertaRepository.findById(alerta.getId()).orElseThrow().getMaquina().getId());
		assertFalse(maquinaRepository.existsById(maquina.getId()));
		assertFalse(leituraRepository.existsById(leitura.id()));
	}

	@Test
	void exclusoesExigemTrabalhadorECascateiamAsLeiturasEAlertas() {
		Maquina maquina = criarMaquina("Máquina para excluir");
		LocalDateTime inicio = LocalDateTime.now().minusMinutes(1);
		var leitura = leituraService.cadastrarLeitura(new LeituraRequestDTO(
				maquina.getId(), inicio, inicio.plusSeconds(30), BigDecimal.TEN, "un"));
		alertaService.abrirSeNecessario(maquina, TipoRegra.LIMITE_MINIMO);

		ResponseStatusException semAutorizacao = assertThrows(ResponseStatusException.class,
				() -> maquinaService.excluir(maquina.getId(), "DESCONHECIDO"));
		assertEquals(HttpStatus.BAD_REQUEST, semAutorizacao.getStatusCode());

		leituraService.excluir(leitura.id(), CODIGO_TRABALHADOR);
		assertFalse(leituraRepository.existsById(leitura.id()));
		maquinaService.excluir(maquina.getId(), CODIGO_TRABALHADOR);
		assertFalse(maquinaRepository.existsById(maquina.getId()));
		assertTrue(alertaRepository.findAll().isEmpty());
	}

	@Test
	@DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
	void restauraMaquinasLeiturasAlertasEConfiguracaoDoSnapshot() {
		Maquina maquina = criarMaquina("Máquina original");
		LocalDateTime inicio = LocalDateTime.now().minusMinutes(1);
		leituraService.cadastrarLeitura(new LeituraRequestDTO(
				maquina.getId(), inicio, inicio.plusSeconds(30), BigDecimal.TEN, "un"));
		alertaService.abrirSeNecessario(maquina, TipoRegra.LIMITE_MINIMO);
		configuracao.setJanelaIndicadoresSegundos(420);
		configuracao.setLimiteAusenciaSegundos(180);
		versaoService.criarAntesDeAlteracao("Estado base dos testes");
		Long versaoId = versaoRepository.findAll().stream()
				.mapToLong(version -> version.getId())
				.max()
				.orElseThrow();

		maquina.setNome("Máquina alterada");
		maquinaRepository.save(maquina);
		Maquina extra = criarMaquina("Máquina posterior");
		alertaService.abrirSeNecessario(extra, TipoRegra.SUPERPRODUCAO);
		configuracao.setJanelaIndicadoresSegundos(90);
		configuracao.setLimiteAusenciaSegundos(90);

		versaoService.restaurar(versaoId, CODIGO_TRABALHADOR);

		List<Maquina> maquinas = maquinaRepository.findAll();
		assertEquals(1, maquinas.size());
		assertEquals("Máquina original", maquinas.get(0).getNome());
		assertEquals(1, leituraRepository.findByMaquinaId(maquina.getId()).orElse(List.of()).size());
		assertEquals(1, alertaRepository.findByMaquinaAndTipoRegraAndEstadoNot(
				maquinas.get(0), TipoRegra.LIMITE_MINIMO, EstadoAlerta.RESOLVIDO).size());
		assertEquals(420, configuracao.getJanelaIndicadoresSegundos());
		assertEquals(180, configuracao.getLimiteAusenciaSegundos());
		assertEquals(2, versaoRepository.count());
	}

	@Test
	void leituraNovaNaoCriaVersaoMasEdicaoManualCriaSnapshot() {
		Maquina maquina = criarMaquina("Máquina para histórico de versões");
		long versoesAntes = versaoRepository.count();
		LocalDateTime inicio = LocalDateTime.now().minusMinutes(1);
		leituraService.cadastrarLeitura(new LeituraRequestDTO(
				maquina.getId(), inicio, inicio.plusSeconds(30), BigDecimal.TEN, "un"));

		assertEquals(versoesAntes, versaoRepository.count());

		maquinaService.atualizar(maquina.getId(), new MaquinaRequestDTO(
				"Máquina editada", "un", BigDecimal.ONE, BigDecimal.valueOf(60),
				null, null, 7, CODIGO_TRABALHADOR));
		assertEquals(versoesAntes + 1, versaoRepository.count());
	}

	@Test
	@DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
	void editarDadosEIdNaMesmaOperacaoCriaUmSnapshotPorRegistro() {
		Maquina maquina = criarMaquina("Máquina editável");
		LocalDateTime inicio = LocalDateTime.now().minusMinutes(1);
		var leitura = leituraService.cadastrarLeitura(new LeituraRequestDTO(
				maquina.getId(), inicio, inicio.plusSeconds(30), BigDecimal.TEN, "un"));

		long versoesAntes = versaoRepository.count();
		var maquinaEditada = maquinaService.atualizar(maquina.getId(), new MaquinaRequestDTO(
				"Máquina renomeada", "un", BigDecimal.ONE, BigDecimal.valueOf(60),
				null, null, 7, CODIGO_TRABALHADOR, 7000L));

		assertEquals(7000L, maquinaEditada.id());
		assertEquals("Máquina renomeada", maquinaEditada.nome());
		assertEquals(7000L, leituraRepository.findById(leitura.id()).orElseThrow()
				.getMaquina().getId());
		assertEquals(versoesAntes + 1, versaoRepository.count());

		var leituraEditada = leituraService.atualizar(leitura.id(), new LeituraRequestDTO(
				7000L, inicio, inicio.plusSeconds(30), BigDecimal.valueOf(12), "un",
				leitura.chaveEvento(), CODIGO_TRABALHADOR, 8000L));

		assertEquals(8000L, leituraEditada.id());
		assertEquals(0, leituraEditada.quantidade().compareTo(BigDecimal.valueOf(12)));
		assertFalse(leituraRepository.existsById(leitura.id()));
		assertEquals(versoesAntes + 2, versaoRepository.count());
	}

	private Maquina criarMaquina(String nome) {
		Maquina maquina = new Maquina();
		maquina.setNome(nome);
		maquina.setUnidade("un");
		maquina.setLimiteMin(BigDecimal.ONE);
		maquina.setIntervaloSeg(BigDecimal.valueOf(60));
		return maquinaRepository.save(maquina);
	}
}
