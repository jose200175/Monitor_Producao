package com.industria.monitor.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.industria.monitor.configuracao.ConfiguracaoMonitoramentoRuntime;
import com.industria.monitor.dto.versao.VersaoSistemaResponseDTO;
import com.industria.monitor.model.Alerta;
import com.industria.monitor.model.Leitura;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.VersaoSistema;
import com.industria.monitor.repository.AlertaRepository;
import com.industria.monitor.repository.LeituraRepository;
import com.industria.monitor.repository.MaquinaRepository;
import com.industria.monitor.repository.TrabalhadorRepository;
import com.industria.monitor.repository.VersaoSistemaRepository;

import jakarta.persistence.EntityManager;

/**
 * Cria, lista e restaura snapshots do estado persistente do sistema.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@Service
public class VersaoSistemaService {

	private final VersaoSistemaRepository versaoRepository;
	private final MaquinaRepository maquinaRepository;
	private final LeituraRepository leituraRepository;
	private final AlertaRepository alertaRepository;
	private final TrabalhadorRepository trabalhadorRepository;
	private final ConfiguracaoMonitoramentoRuntime configuracao;
	private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
	private final JdbcTemplate jdbcTemplate;
	private final EntityManager entityManager;

	public VersaoSistemaService(
			VersaoSistemaRepository versaoRepository,
			MaquinaRepository maquinaRepository,
			LeituraRepository leituraRepository,
			AlertaRepository alertaRepository,
			TrabalhadorRepository trabalhadorRepository,
			ConfiguracaoMonitoramentoRuntime configuracao,
			JdbcTemplate jdbcTemplate,
			EntityManager entityManager) {
		this.versaoRepository = versaoRepository;
		this.maquinaRepository = maquinaRepository;
		this.leituraRepository = leituraRepository;
		this.alertaRepository = alertaRepository;
		this.trabalhadorRepository = trabalhadorRepository;
		this.configuracao = configuracao;
		this.jdbcTemplate = jdbcTemplate;
		this.entityManager = entityManager;
	}

	/**
	 * Lista as versões da mais recente para a mais antiga.
	 *
	 * @return versões registradas
	 */
	@Transactional(readOnly = true)
	public List<VersaoSistemaResponseDTO> listar() {
		return versaoRepository.findAll().stream()
				.sorted(Comparator.comparing(VersaoSistema::getCriadoEm).reversed())
				.map(VersaoSistemaResponseDTO::fromEntity)
				.toList();
	}

	/**
	 * Salva uma cópia do estado atual antes de uma alteração significativa.
	 *
	 * @param descricao motivo da criação da versão
	 * @throws IllegalStateException se o estado não puder ser serializado
	 */
	@Transactional
	public void criarAntesDeAlteracao(String descricao) {
		VersaoSistema versao = new VersaoSistema();
		versao.setDescricao(descricao);
		try {
			versao.setSnapshotJson(objectMapper.writeValueAsString(capturarEstado()));
		} catch (JsonProcessingException exception) {
			throw new IllegalStateException("Não foi possível registrar a versão anterior do sistema.", exception);
		}
		versaoRepository.save(versao);
	}

	/**
	 * Restaura os dados e parâmetros de monitoramento guardados em uma versão.
	 *
	 * @param versaoId identificador da versão a restaurar
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @throws ResponseStatusException se os dados de acesso, a versão ou o snapshot forem inválidos
	 * @throws IllegalStateException se o snapshot referenciar entidades inexistentes ou o banco não for compatível
	 */
	@Transactional
	public void restaurar(Long versaoId, String codigoTrabalhador) {
		if (codigoTrabalhador == null || codigoTrabalhador.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o código do trabalhador");
		}
		Trabalhador responsavel = trabalhadorRepository.findByCodigo(codigoTrabalhador.trim())
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.BAD_REQUEST, "Código de trabalhador não cadastrado"));
		VersaoSistema versao = versaoRepository.findById(versaoId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Versão não encontrada"));
		EstadoSistema estado;
		try {
			estado = objectMapper.readValue(versao.getSnapshotJson(), EstadoSistema.class);
		} catch (JsonProcessingException exception) {
			throw new ResponseStatusException(
					HttpStatus.INTERNAL_SERVER_ERROR, "O conteúdo da versão está inválido", exception);
		}

		criarAntesDeAlteracao("Estado atual antes de restaurar a versão " + versaoId
				+ " pelo trabalhador " + responsavel.getCodigo());

		alertaRepository.deleteAllInBatch();
		leituraRepository.deleteAllInBatch();
		maquinaRepository.deleteAllInBatch();
		entityManager.flush();
		entityManager.clear();

		Map<String, Trabalhador> trabalhadores = new HashMap<>();
		trabalhadorRepository.findAll().forEach(item -> trabalhadores.put(item.getCodigo(), item));
		Set<Long> maquinas = new HashSet<>();

		for (MaquinaEstado item : estado.maquinas()) {
			jdbcTemplate.update(
					"INSERT INTO maquinas (id, nome, unidade, limite_min, intervalo_seg, "
							+ "limite_superproducao, manutencao_programada_em, antecedencia_manutencao_dias, "
							+ "responsavel_edicao_id, criado_em) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
					item.id(),
					item.nome(),
					item.unidade(),
					item.limiteMin(),
					item.intervaloSeg(),
					item.limiteSuperproducao(),
					item.manutencaoProgramadaEm() == null
							? null : java.sql.Date.valueOf(item.manutencaoProgramadaEm()),
					item.antecedenciaManutencaoDias(),
					idTrabalhador(trabalhadores, item.codigoResponsavelEdicao()),
					java.sql.Timestamp.valueOf(item.criadoEm()));
			maquinas.add(item.id());
		}

		for (LeituraEstado item : estado.leituras()) {
			exigirMaquina(maquinas, item.maquinaId());
			jdbcTemplate.update(
					"INSERT INTO leituras (id, maquina_id, responsavel_edicao_id, inicio_intervalo, "
							+ "fim_intervalo, quantidade, unidade, chave_evento, criado_em) "
							+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
					item.id(),
					item.maquinaId(),
					idTrabalhador(trabalhadores, item.codigoResponsavelEdicao()),
					java.sql.Timestamp.valueOf(item.inicioIntervalo()),
					java.sql.Timestamp.valueOf(item.fimIntervalo()),
					item.quantidade(),
					item.unidade(),
					item.chaveEvento(),
					java.sql.Timestamp.valueOf(item.criadoEm()));
		}

		for (AlertaEstado item : estado.alertas()) {
			exigirMaquina(maquinas, item.maquinaId());
			jdbcTemplate.update(
					"INSERT INTO alertas (id, maquina_id, tipo_regra, estado_alerta, responsavel_id, "
							+ "observacoes, criado_em) VALUES (?, ?, ?, ?, ?, ?, ?)",
					item.id(),
					item.maquinaId(),
					item.tipoRegra().name(),
					item.estado().name(),
					idTrabalhador(trabalhadores, item.codigoResponsavel()),
					item.observacoes(),
					java.sql.Timestamp.valueOf(item.criadoEm()));
		}

		configuracao.setJanelaIndicadoresSegundos(estado.janelaIndicadoresSegundos());
		configuracao.setLimiteAusenciaSegundos(estado.limiteAusenciaSegundos() > 0
				? estado.limiteAusenciaSegundos()
				: ConfiguracaoMonitoramentoRuntime.LIMITE_AUSENCIA_PADRAO_SEGUNDOS);
		ajustarSequenciasIdentidade();
	}

	private EstadoSistema capturarEstado() {
		List<MaquinaEstado> maquinas = maquinaRepository.findAll().stream()
				.map(item -> new MaquinaEstado(
						item.getId(), item.getNome(), item.getUnidade(), item.getLimiteMin(),
						item.getIntervaloSeg(), item.getLimiteSuperproducao(),
						item.getManutencaoProgramadaEm(), item.getAntecedenciaManutencaoDias(),
						item.getCriadoEm(), codigo(item.getResponsavelEdicao())))
				.toList();
		List<LeituraEstado> leituras = leituraRepository.findAll().stream()
				.map(item -> new LeituraEstado(
						item.getId(), item.getMaquina().getId(), item.getInicioIntervalo(),
						item.getFimIntervalo(), item.getQuantidade(), item.getUnidade(),
						item.getChaveEvento(), item.getCriadoEm(), codigo(item.getResponsavelEdicao())))
				.toList();
		List<AlertaEstado> alertas = alertaRepository.findAll().stream()
				.map(item -> new AlertaEstado(
						item.getId(), item.getMaquina().getId(), item.getTipoRegra(),
						item.getEstado(), codigo(item.getResponsavel()), item.getObservacoes(),
						item.getCriadoEm()))
				.toList();
		return new EstadoSistema(
				configuracao.getJanelaIndicadoresSegundos(),
				configuracao.getLimiteAusenciaSegundos(),
				maquinas, leituras, alertas);
	}

	private void exigirMaquina(Set<Long> maquinas, Long id) {
		if (!maquinas.contains(id)) {
			throw new IllegalStateException("A versão contém uma leitura ou alerta sem máquina associada: " + id);
		}
	}

	private Long idTrabalhador(Map<String, Trabalhador> trabalhadores, String codigo) {
		if (codigo == null) {
			return null;
		}
		Trabalhador trabalhador = trabalhadores.get(codigo);
		if (trabalhador == null) {
			throw new IllegalStateException(
					"A versão referencia um trabalhador que não existe mais: " + codigo);
		}
		return trabalhador.getId();
	}

	private String codigo(Trabalhador trabalhador) {
		return trabalhador == null ? null : trabalhador.getCodigo();
	}

	/**
	 * Ajusta os contadores de identidade das tabelas após a restauração.
	 *
	 * @throws IllegalStateException se não for possível identificar ou suportar o banco de dados
	 */
	public void ajustarSequenciasIdentidade() {
		String productName;
		try (Connection connection = jdbcTemplate.getDataSource().getConnection()) {
			productName = connection.getMetaData().getDatabaseProductName();
		} catch (SQLException | NullPointerException exception) {
			throw new IllegalStateException("Não foi possível identificar o banco para restaurar os IDs.", exception);
		}
		for (String tabela : List.of("maquinas", "leituras", "alertas")) {
			Long maximo = jdbcTemplate.queryForObject(
					"SELECT COALESCE(MAX(id), 0) FROM " + tabela, Long.class);
			long proximo = maximo + 1;
			if (productName.toLowerCase(java.util.Locale.ROOT).contains("postgresql")) {
				jdbcTemplate.queryForObject(
						"SELECT setval(pg_get_serial_sequence(?, 'id'), ?, ?)",
						Long.class, tabela, Math.max(1L, maximo), maximo > 0);
			} else if (productName.toLowerCase(java.util.Locale.ROOT).contains("h2")) {
				jdbcTemplate.execute("ALTER TABLE " + tabela + " ALTER COLUMN id RESTART WITH " + proximo);
			} else {
				throw new IllegalStateException("Banco não suportado para restauração das versões: " + productName);
			}
		}
	}

	/**
	 * Representa as configurações e entidades incluídas em um snapshot.
	 *
	 * @param janelaIndicadoresSegundos janela de indicadores em segundos
	 * @param limiteAusenciaSegundos limite para ausência de leituras em segundos
	 * @param maquinas máquinas incluídas
	 * @param leituras leituras incluídas
	 * @param alertas alertas incluídos
	 */
	public record EstadoSistema(
			int janelaIndicadoresSegundos,
			int limiteAusenciaSegundos,
			List<MaquinaEstado> maquinas,
			List<LeituraEstado> leituras,
			List<AlertaEstado> alertas) {
	}

	/**
	 * Representa uma máquina serializada em um snapshot.
	 *
	 * @param id identificador da máquina
	 * @param nome nome da máquina
	 * @param unidade unidade de produção
	 * @param limiteMin limite mínimo de produção
	 * @param intervaloSeg intervalo de referência em segundos
	 * @param limiteSuperproducao limite opcional de superprodução
	 * @param manutencaoProgramadaEm data de manutenção, se houver
	 * @param antecedenciaManutencaoDias antecedência do alerta de manutenção
	 * @param criadoEm data de criação
	 * @param codigoResponsavelEdicao código do trabalhador responsável pela edição
	 */
	public record MaquinaEstado(
			Long id,
			String nome,
			String unidade,
			BigDecimal limiteMin,
			BigDecimal intervaloSeg,
			BigDecimal limiteSuperproducao,
			LocalDate manutencaoProgramadaEm,
			Integer antecedenciaManutencaoDias,
			LocalDateTime criadoEm,
			String codigoResponsavelEdicao) {
	}

	/**
	 * Representa uma leitura serializada em um snapshot.
	 *
	 * @param id identificador da leitura
	 * @param maquinaId identificador da máquina de origem
	 * @param inicioIntervalo início do período medido
	 * @param fimIntervalo fim do período medido
	 * @param quantidade quantidade produzida
	 * @param unidade unidade da quantidade
	 * @param chaveEvento chave de idempotência
	 * @param criadoEm data de criação
	 * @param codigoResponsavelEdicao código do trabalhador responsável pela edição
	 */
	public record LeituraEstado(
			Long id,
			Long maquinaId,
			LocalDateTime inicioIntervalo,
			LocalDateTime fimIntervalo,
			BigDecimal quantidade,
			String unidade,
			String chaveEvento,
			LocalDateTime criadoEm,
			String codigoResponsavelEdicao) {
	}

	/**
	 * Representa um alerta serializado em um snapshot.
	 *
	 * @param id identificador do alerta
	 * @param maquinaId identificador da máquina associada
	 * @param tipoRegra regra que originou o alerta
	 * @param estado estado atual do alerta
	 * @param codigoResponsavel código do trabalhador responsável
	 * @param observacoes observações da intervenção
	 * @param criadoEm data de criação
	 */
	public record AlertaEstado(
			Long id,
			Long maquinaId,
			com.industria.monitor.model.enums.TipoRegra tipoRegra,
			com.industria.monitor.model.enums.EstadoAlerta estado,
			String codigoResponsavel,
			String observacoes,
			LocalDateTime criadoEm) {
	}
}
