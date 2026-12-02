package com.industria.monitor.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.industria.monitor.dto.leitura.LeituraRequestDTO;
import com.industria.monitor.dto.leitura.LeituraResponseDTO;
import com.industria.monitor.dto.maquina.IndicadorProducaoResponseDTO;
import com.industria.monitor.configuracao.ConfiguracaoMonitoramentoRuntime;
import com.industria.monitor.model.Leitura;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.enums.StatusProducao;
import com.industria.monitor.repository.LeituraRepository;
import com.industria.monitor.repository.MaquinaRepository;
import com.industria.monitor.repository.TrabalhadorRepository;
import com.industria.monitor.regra.RegraProducao;
import com.industria.monitor.util.HorarioAplicacao;

import jakarta.validation.Valid;

/**
 * Coordena o cadastro, a consulta e a avaliação das leituras de produção.
 */
@Service
public class LeituraService {

	private final LeituraRepository repository;
	private final MaquinaRepository maquinaRepository;
	private final AlertaService alertaService;
	private final MonitoramentoAusenciaService ausenciaService;
	private final ConfiguracaoMonitoramentoRuntime configuracao;
	private final TrabalhadorRepository trabalhadorRepository;
	private final VersaoSistemaService versaoService;
	private final JdbcTemplate jdbcTemplate;
	private final List<RegraProducao> regrasProducao;

	public LeituraService(
			MaquinaRepository maquinaRepository,
			LeituraRepository repository,
			AlertaService alertaService,
			MonitoramentoAusenciaService ausenciaService,
			ConfiguracaoMonitoramentoRuntime configuracao,
			TrabalhadorRepository trabalhadorRepository,
			VersaoSistemaService versaoService,
			JdbcTemplate jdbcTemplate,
			List<RegraProducao> regrasProducao) {
		this.repository = repository;
		this.maquinaRepository = maquinaRepository;
		this.alertaService = alertaService;
		this.ausenciaService = ausenciaService;
		this.configuracao = configuracao;
		this.trabalhadorRepository = trabalhadorRepository;
		this.versaoService = versaoService;
		this.jdbcTemplate = jdbcTemplate;
		this.regrasProducao = List.copyOf(regrasProducao);
	}

	/**
	 * Registra uma leitura e atualiza os alertas relacionados à máquina.
	 *
	 * @param dto dados da leitura
	 * @return leitura persistida
	 * @throws ResponseStatusException se os dados forem inválidos, duplicados ou a máquina não existir
	 */
	@Transactional
	public LeituraResponseDTO cadastrarLeitura(@Valid LeituraRequestDTO dto) {
		validarDados(dto);

		boolean existe = repository.findByMaquinaId(dto.maquinaId())
				.orElse(List.of())
				.stream()
				.anyMatch(leituraExistente ->
						leituraExistente.getInicioIntervalo().equals(dto.inicioIntervalo())
								&& leituraExistente.getFimIntervalo().equals(dto.fimIntervalo()));
		if (existe) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Leitura já registrada para essa máquina nesse período");
		}
		if (dto.chaveEvento() != null && repository.existsByChaveEvento(dto.chaveEvento())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Chave de evento já utilizada");
		}

		Maquina maquina = maquinaRepository.findById(dto.maquinaId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Máquina não encontrada"));
		Leitura leitura = new Leitura();
		leitura.setMaquina(maquina);
		leitura.setInicioIntervalo(dto.inicioIntervalo());
		leitura.setFimIntervalo(dto.fimIntervalo());
		leitura.setQuantidade(dto.quantidade());
		leitura.setUnidade(dto.unidade());
		leitura.setChaveEvento(dto.chaveEvento() == null ? UUID.randomUUID().toString() : dto.chaveEvento());

		Leitura leituraSalva = repository.save(leitura);
		LocalDateTime agora = HorarioAplicacao.agora();
		ausenciaService.atualizarEstado(maquina, agora);
		atualizarAlertasDeProducao(maquina, calcularQuantidade(maquina, agora));
		return LeituraResponseDTO.fromEntity(leituraSalva);
	}

	/**
	 * Atualiza uma leitura, registrando a versão anterior do sistema.
	 *
	 * @param leituraId identificador da leitura
	 * @param dto dados atualizados e código do trabalhador responsável
	 * @return leitura atualizada
	 * @throws ResponseStatusException se a leitura, máquina ou trabalhador não existir, ou houver conflito
	 */
	@Transactional
	public LeituraResponseDTO atualizar(Long leituraId, @Valid LeituraRequestDTO dto) {
		validarDados(dto);
		if (dto.codigoResponsavelEdicao() == null || dto.codigoResponsavelEdicao().isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Informe o código do trabalhador responsável pela edição");
		}
		Leitura leitura = repository.findById(leituraId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leitura não encontrada"));
		boolean periodoDuplicado = repository.findByMaquinaId(dto.maquinaId())
				.orElse(List.of())
				.stream()
				.anyMatch(outra -> !outra.getId().equals(leituraId)
						&& outra.getInicioIntervalo().equals(dto.inicioIntervalo())
						&& outra.getFimIntervalo().equals(dto.fimIntervalo()));
		if (periodoDuplicado) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Já existe uma leitura para essa máquina nesse período");
		}
		String chaveEvento = dto.chaveEvento() == null ? leitura.getChaveEvento() : dto.chaveEvento();
		if (repository.existsByChaveEventoAndIdNot(chaveEvento, leituraId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Chave de evento já utilizada");
		}

		Maquina maquina = maquinaRepository.findById(dto.maquinaId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Máquina não encontrada"));
		Trabalhador responsavel = trabalhadorRepository.findByCodigo(dto.codigoResponsavelEdicao().trim())
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.BAD_REQUEST, "Código de trabalhador não cadastrado"));
		Long novoId = dto.novoId();
		if (novoId != null && novoId <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O novo ID deve ser positivo");
		}
		if (novoId != null && !novoId.equals(leituraId) && repository.existsById(novoId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "O novo ID já está em uso");
		}
		versaoService.criarAntesDeAlteracao("Antes de editar a leitura " + leituraId);
		leitura.setMaquina(maquina);
		leitura.setInicioIntervalo(dto.inicioIntervalo());
		leitura.setFimIntervalo(dto.fimIntervalo());
		leitura.setQuantidade(dto.quantidade());
		leitura.setUnidade(dto.unidade());
		leitura.setChaveEvento(chaveEvento);
		leitura.setResponsavelEdicao(responsavel);
		if (novoId != null && !novoId.equals(leituraId)) {
			return migrarId(leitura, novoId, responsavel);
		}
		return LeituraResponseDTO.fromEntity(repository.save(leitura));
	}

	/**
	 * Exclui uma leitura após registrar uma versão anterior do sistema.
	 *
	 * @param leituraId identificador da leitura
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @throws ResponseStatusException se o trabalhador ou a leitura não existir
	 */
	@Transactional
	public void excluir(Long leituraId, String codigoTrabalhador) {
		Trabalhador responsavel = exigirTrabalhador(codigoTrabalhador);
		Leitura leitura = repository.findById(leituraId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leitura não encontrada"));
		versaoService.criarAntesDeAlteracao(
				"Antes de excluir a leitura " + leituraId + " por " + responsavel.getCodigo());
		repository.delete(leitura);
	}

	/**
	 * Altera o identificador de uma leitura após validar o trabalhador responsável.
	 *
	 * @param leituraId identificador atual
	 * @param novoId identificador desejado
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @return leitura com o identificador atualizado
	 * @throws ResponseStatusException se os dados forem inválidos, o trabalhador não existir ou o ID estiver ocupado
	 */
	@Transactional
	public LeituraResponseDTO alterarId(Long leituraId, Long novoId, String codigoTrabalhador) {
		Trabalhador responsavel = exigirTrabalhador(codigoTrabalhador);
		Leitura existente = repository.findById(leituraId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leitura não encontrada"));
		if (novoId == null || novoId <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O novo ID deve ser positivo");
		}
		if (novoId.equals(leituraId)) {
			return LeituraResponseDTO.fromEntity(existente);
		}
		if (repository.existsById(novoId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "O novo ID já está em uso");
		}

		versaoService.criarAntesDeAlteracao("Antes de alterar o ID da leitura " + leituraId + " para " + novoId);
		return migrarId(existente, novoId, responsavel);
	}

	private LeituraResponseDTO migrarId(Leitura existente, Long novoId, Trabalhador responsavel) {
		repository.delete(existente);
		repository.flush();
		jdbcTemplate.update(
				"INSERT INTO leituras (id, maquina_id, responsavel_edicao_id, inicio_intervalo, "
						+ "fim_intervalo, quantidade, unidade, chave_evento, criado_em) "
						+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
				novoId,
				existente.getMaquina().getId(),
				responsavel.getId(),
				java.sql.Timestamp.valueOf(existente.getInicioIntervalo()),
				java.sql.Timestamp.valueOf(existente.getFimIntervalo()),
				existente.getQuantidade(),
				existente.getUnidade(),
				existente.getChaveEvento(),
				java.sql.Timestamp.valueOf(existente.getCriadoEm()));
		LeituraResponseDTO response = LeituraResponseDTO.fromEntity(repository.findById(novoId)
				.orElseThrow(() -> new IllegalStateException("A leitura com o novo ID não foi criada")));
		versaoService.ajustarSequenciasIdentidade();
		return response;
	}

	private Trabalhador exigirTrabalhador(String codigoTrabalhador) {
		if (codigoTrabalhador == null || codigoTrabalhador.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o código do trabalhador");
		}
		return trabalhadorRepository.findByCodigo(codigoTrabalhador.trim())
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.BAD_REQUEST, "Código de trabalhador não cadastrado"));
	}

	private void validarDados(LeituraRequestDTO dto) {
		if (dto == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados da leitura inválidos");
		}
		if (dto.maquinaId() == null || dto.inicioIntervalo() == null || dto.fimIntervalo() == null
				|| !dto.inicioIntervalo().isBefore(dto.fimIntervalo())
				|| dto.quantidade() == null || dto.quantidade().signum() < 0
				|| dto.unidade() == null || dto.unidade().isBlank()
				|| (dto.chaveEvento() != null
						&& (dto.chaveEvento().isBlank() || dto.chaveEvento().length() > 64))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados da leitura inválidos");
		}
	}

	/**
	 * Lista todas as leituras associadas a uma máquina.
	 *
	 * @param maquinaId identificador da máquina
	 * @return leituras encontradas, ou lista vazia quando não houver registros
	 */
	@Transactional(readOnly = true)
	public List<LeituraResponseDTO> findByMaquinaId(Long maquinaId) {
		return repository.findByMaquinaId(maquinaId)
				.orElse(List.of())
				.stream()
				.map(LeituraResponseDTO::fromEntity)
				.toList();
	}

	/**
	 * Lista as leituras da máquina que intersectam a janela recente solicitada.
	 *
	 * @param maquinaId identificador da máquina
	 * @param periodoSegundos tamanho da janela em segundos
	 * @return leituras que intersectam o período
	 * @throws ResponseStatusException se o período for inválido
	 */
	@Transactional(readOnly = true)
	public List<LeituraResponseDTO> findByMaquinaId(Long maquinaId, int periodoSegundos) {
		validarPeriodo(periodoSegundos);
		LocalDateTime agora = HorarioAplicacao.agora();
		return repository.findByMaquinaIdAndFimIntervaloAfterAndInicioIntervaloBefore(
						maquinaId, agora.minusSeconds(periodoSegundos), agora)
				.stream()
				.map(LeituraResponseDTO::fromEntity)
				.toList();
	}

	/**
	 * Calcula os indicadores usando a janela de monitoramento configurada.
	 *
	 * @param maquinaId identificador da máquina
	 * @return indicadores de produção
	 * @throws ResponseStatusException se a máquina não existir
	 */
	@Transactional
	public IndicadorProducaoResponseDTO buscarIndicadores(Long maquinaId) {
		return buscarIndicadores(maquinaId, configuracao.getJanelaIndicadoresSegundos());
	}

	/**
	 * Calcula os indicadores de produção para o período solicitado.
	 *
	 * @param maquinaId identificador da máquina
	 * @param periodoSegundos tamanho da janela em segundos
	 * @return indicadores de produção e limite proporcional ao período
	 * @throws ResponseStatusException se o período for inválido ou a máquina não existir
	 */
	@Transactional
	public IndicadorProducaoResponseDTO buscarIndicadores(Long maquinaId, int periodoSegundos) {
		validarPeriodo(periodoSegundos);
		Maquina maquina = maquinaRepository.findById(maquinaId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Máquina não encontrada"));
		LocalDateTime agora = HorarioAplicacao.agora();
		boolean semDados = ausenciaService.atualizarEstado(maquina, agora);
		Duration periodo = Duration.ofSeconds(periodoSegundos);
		BigDecimal quantidade = calcularQuantidade(maquina, agora, periodo);
		BigDecimal quantidadeDaRegra = calcularQuantidade(maquina, agora, configuracao.getJanelaIndicadores());
		atualizarAlertasDeProducao(maquina, quantidadeDaRegra);
		BigDecimal limiteDoPeriodo = maquina.getLimiteMin()
				.multiply(BigDecimal.valueOf(periodoSegundos))
				.divide(maquina.getIntervaloSeg(), MathContext.DECIMAL128);
		BigDecimal limiteSuperproducaoDoPeriodo = maquina.getLimiteSuperproducao() == null
				? null
				: maquina.getLimiteSuperproducao()
						.multiply(BigDecimal.valueOf(periodoSegundos))
						.divide(maquina.getIntervaloSeg(), MathContext.DECIMAL128);

		StatusProducao status = semDados
				? StatusProducao.SEM_DADOS
				: quantidade.compareTo(limiteDoPeriodo) < 0
						? StatusProducao.BAIXA
						: limiteSuperproducaoDoPeriodo != null
								&& quantidade.compareTo(limiteSuperproducaoDoPeriodo) > 0
										? StatusProducao.SUPERPRODUCAO
						: StatusProducao.NORMAL;
		return new IndicadorProducaoResponseDTO(
				maquina.getId(),
				agora.minus(periodo),
				agora,
				quantidade,
				limiteDoPeriodo,
				maquina.getUnidade(),
				status);
	}

	/**
	 * Reavalia as regras de produção da máquina e abre alertas quando necessário.
	 *
	 * @param maquinaId identificador da máquina
	 * @throws ResponseStatusException se a máquina não existir
	 */
	@Transactional
	public void verificarAlertasDeProducao(Long maquinaId) {
		Maquina maquina = maquinaRepository.findById(maquinaId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Máquina não encontrada"));
		atualizarAlertasDeProducao(maquina, calcularQuantidade(maquina, HorarioAplicacao.agora()));
	}

	private void atualizarAlertasDeProducao(Maquina maquina, BigDecimal quantidade) {
		regrasProducao.stream()
				.filter(regra -> regra.violada(maquina, quantidade))
				.forEach(regra -> alertaService.abrirSeNecessario(maquina, regra.tipoRegra()));
	}

	private BigDecimal calcularQuantidade(Maquina maquina, LocalDateTime agora) {
		return calcularQuantidade(maquina, agora, configuracao.getJanelaIndicadores());
	}

	private BigDecimal calcularQuantidade(Maquina maquina, LocalDateTime agora, Duration periodo) {
		LocalDateTime inicioJanela = agora.minus(periodo);
		List<Leitura> leituras = repository.findByMaquinaIdAndFimIntervaloAfterAndInicioIntervaloBefore(
				maquina.getId(), inicioJanela, agora);

		BigDecimal total = BigDecimal.ZERO;
		for (Leitura leitura : leituras) {
			LocalDateTime inicioSobreposicao = leitura.getInicioIntervalo().isAfter(inicioJanela)
					? leitura.getInicioIntervalo() : inicioJanela;
			LocalDateTime fimSobreposicao = leitura.getFimIntervalo().isBefore(agora)
					? leitura.getFimIntervalo() : agora;
			Duration duracaoLeitura = Duration.between(leitura.getInicioIntervalo(), leitura.getFimIntervalo());
			Duration duracaoSobreposta = Duration.between(inicioSobreposicao, fimSobreposicao);
			if (duracaoLeitura.isZero() || duracaoLeitura.isNegative() || duracaoSobreposta.isNegative()) {
				continue;
			}

			BigDecimal proporcao = segundos(duracaoSobreposta)
					.divide(segundos(duracaoLeitura), MathContext.DECIMAL128);
			total = total.add(leitura.getQuantidade().multiply(proporcao));
		}
		return total;
	}

	private void validarPeriodo(int periodoSegundos) {
		if (periodoSegundos <= 0 || periodoSegundos > 31_536_000) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"O período deve ser entre 1 segundo e 1 ano");
		}
	}

	private BigDecimal segundos(Duration duracao) {
		return BigDecimal.valueOf(duracao.getSeconds())
				.add(BigDecimal.valueOf(duracao.getNano(), 9));
	}

}
