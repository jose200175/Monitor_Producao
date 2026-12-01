package com.industria.monitor.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.industria.monitor.dto.maquina.MaquinaRequestDTO;
import com.industria.monitor.dto.maquina.MaquinaResponseDTO;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.repository.MaquinaRepository;
import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.repository.TrabalhadorRepository;
import com.industria.monitor.repository.LeituraRepository;
import com.industria.monitor.repository.AlertaRepository;

import jakarta.transaction.Transactional;
import jakarta.validation.Valid;

/**
 * Executa operações de domínio para cadastro e manutenção das máquinas.
 *
  
 */
@Service
public class MaquinaService {
	private static final BigDecimal INTERVALO_PADRAO_SEG = new BigDecimal("60");

	private final MaquinaRepository repository;
	private final TrabalhadorRepository trabalhadorRepository;
	private final LeituraRepository leituraRepository;
	private final AlertaRepository alertaRepository;
	private final VersaoSistemaService versaoService;
	private final JdbcTemplate jdbcTemplate;
	
	public MaquinaService(
			MaquinaRepository maquinaRepository,
			TrabalhadorRepository trabalhadorRepository,
			LeituraRepository leituraRepository,
			AlertaRepository alertaRepository,
			VersaoSistemaService versaoService,
			JdbcTemplate jdbcTemplate) {
		this.repository = maquinaRepository;
		this.trabalhadorRepository = trabalhadorRepository;
		this.leituraRepository = leituraRepository;
		this.alertaRepository = alertaRepository;
		this.versaoService = versaoService;
		this.jdbcTemplate = jdbcTemplate;
	}

	/**
	 * Cadastra uma máquina e registra uma versão anterior do estado do sistema.
	 *
	 * @param dto dados e limites operacionais da máquina
	 * @return máquina cadastrada
	 * @throws ResponseStatusException se os dados da máquina não forem informados
	 */
	@Transactional
	public MaquinaResponseDTO criarMaquina(@Valid MaquinaRequestDTO dto) {
		exigirDados(dto);
		versaoService.criarAntesDeAlteracao("Antes de cadastrar a máquina " + dto.nome());
		Maquina maquina = new Maquina();
		maquina.setNome(dto.nome());
		maquina.setIntervaloSeg(intervaloOuPadrao(dto));
		maquina.setLimiteMin(dto.limiteMin());
		maquina.setUnidade(dto.unidade());
		aplicarConfiguracoes(maquina, dto);
		
		Maquina maquinaSalva = repository.save(maquina);
		return MaquinaResponseDTO.fromEntity(maquinaSalva);
		
	}

	/**
	 * Atualiza os dados da máquina e registra quem realizou a edição.
	 *
	 * @param maquinaId identificador da máquina
	 * @param dto dados atualizados e código do trabalhador responsável
	 * @return máquina atualizada
	 * @throws ResponseStatusException se a máquina ou o trabalhador não existir, ou o ID for inválido
	 */
	@Transactional
	public MaquinaResponseDTO atualizar(Long maquinaId, @Valid MaquinaRequestDTO dto) {
		exigirDados(dto);
		Maquina maquina = repository.findById(maquinaId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Máquina não encontrada"));
		if (dto.codigoResponsavelEdicao() == null || dto.codigoResponsavelEdicao().isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Informe o código do trabalhador responsável pela edição");
		}
		Trabalhador responsavel = trabalhadorRepository.findByCodigo(dto.codigoResponsavelEdicao().trim())
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.BAD_REQUEST, "Código de trabalhador não cadastrado"));
		if (dto.novoId() != null) {
			validarNovoId(maquinaId, dto.novoId());
		}

		versaoService.criarAntesDeAlteracao("Antes de editar a máquina " + maquina.getId());
		maquina.setNome(dto.nome());
		maquina.setUnidade(dto.unidade());
		maquina.setLimiteMin(dto.limiteMin());
		maquina.setIntervaloSeg(intervaloOuPadrao(dto));
		aplicarConfiguracoes(maquina, dto);
		maquina.setResponsavelEdicao(responsavel);
		Maquina atualizada = repository.save(maquina);
		if (dto.novoId() != null && !dto.novoId().equals(maquinaId)) {
			return migrarId(atualizada, dto.novoId(), responsavel);
		}
		return MaquinaResponseDTO.fromEntity(atualizada);
	}

	/**
	 * Exclui a máquina e seus alertas e leituras após salvar uma versão anterior.
	 *
	 * @param maquinaId identificador da máquina
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @throws ResponseStatusException se o trabalhador ou a máquina não existir
	 */
	@Transactional
	public void excluir(Long maquinaId, String codigoTrabalhador) {
		Trabalhador responsavel = exigirTrabalhador(codigoTrabalhador);
		Maquina maquina = repository.findById(maquinaId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Máquina não encontrada"));
		versaoService.criarAntesDeAlteracao(
				"Antes de excluir a máquina " + maquina.getId() + " por " + responsavel.getCodigo());
		alertaRepository.deleteAll(alertaRepository.findByMaquina(maquina));
		leituraRepository.deleteAll(leituraRepository.findByMaquinaId(maquinaId).orElse(List.of()));
		alertaRepository.flush();
		leituraRepository.flush();
		maquina.setAlertas(new ArrayList<>());
		maquina.setLeituras(new ArrayList<>());
		repository.delete(maquina);
	}

	/**
	 * Altera o identificador da máquina, preservando suas leituras e alertas.
	 *
	 * @param maquinaId identificador atual
	 * @param novoId identificador desejado
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @return máquina com o identificador atualizado
	 * @throws ResponseStatusException se a máquina ou trabalhador não existir ou o ID for inválido
	 */
	@Transactional
	public MaquinaResponseDTO alterarId(Long maquinaId, Long novoId, String codigoTrabalhador) {
		Trabalhador responsavel = exigirTrabalhador(codigoTrabalhador);
		Maquina maquina = repository.findById(maquinaId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Máquina não encontrada"));
		validarNovoId(maquinaId, novoId);
		if (novoId.equals(maquinaId)) {
			return MaquinaResponseDTO.fromEntity(maquina);
		}

		versaoService.criarAntesDeAlteracao("Antes de alterar o ID da máquina " + maquinaId + " para " + novoId);
		return migrarId(maquina, novoId, responsavel);
	}

	private void validarNovoId(Long idAtual, Long novoId) {
		if (novoId == null || novoId <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O novo ID deve ser positivo");
		}
		if (!novoId.equals(idAtual) && repository.existsById(novoId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "O novo ID já está em uso");
		}
	}

	private MaquinaResponseDTO migrarId(Maquina maquina, Long novoId, Trabalhador responsavel) {
		Long idAntigo = maquina.getId();
		Maquina atualizada = new Maquina();
		atualizada.setId(novoId);
		atualizada.setNome(maquina.getNome());
		atualizada.setUnidade(maquina.getUnidade());
		atualizada.setLimiteMin(maquina.getLimiteMin());
		atualizada.setIntervaloSeg(maquina.getIntervaloSeg());
		atualizada.setLimiteSuperproducao(maquina.getLimiteSuperproducao());
		atualizada.setManutencaoProgramadaEm(maquina.getManutencaoProgramadaEm());
		atualizada.setAntecedenciaManutencaoDias(maquina.getAntecedenciaManutencaoDias());
		atualizada.setCriadoEm(maquina.getCriadoEm());
		atualizada.setResponsavelEdicao(responsavel);
		jdbcTemplate.update(
				"INSERT INTO maquinas (id, nome, unidade, limite_min, intervalo_seg, "
						+ "limite_superproducao, manutencao_programada_em, antecedencia_manutencao_dias, "
						+ "responsavel_edicao_id, criado_em) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
				novoId,
				atualizada.getNome(),
				atualizada.getUnidade(),
				atualizada.getLimiteMin(),
				atualizada.getIntervaloSeg(),
				atualizada.getLimiteSuperproducao(),
				atualizada.getManutencaoProgramadaEm() == null
						? null : java.sql.Date.valueOf(atualizada.getManutencaoProgramadaEm()),
				atualizada.getAntecedenciaManutencaoDias(),
				responsavel.getId(),
				java.sql.Timestamp.valueOf(atualizada.getCriadoEm()));
		Maquina maquinaComNovoId = repository.findById(novoId)
				.orElseThrow(() -> new IllegalStateException("A máquina com o novo ID não foi criada"));

		leituraRepository.findByMaquinaId(idAntigo).orElse(List.of())
				.forEach(leitura -> leitura.setMaquina(maquinaComNovoId));
		leituraRepository.flush();
		alertaRepository.findByMaquina(maquina)
				.forEach(alerta -> alerta.setMaquina(maquinaComNovoId));
		alertaRepository.flush();
		repository.delete(maquina);
		repository.flush();
		versaoService.ajustarSequenciasIdentidade();
		return MaquinaResponseDTO.fromEntity(maquinaComNovoId);
	}

	private Trabalhador exigirTrabalhador(String codigoTrabalhador) {
		if (codigoTrabalhador == null || codigoTrabalhador.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o código do trabalhador");
		}
		return trabalhadorRepository.findByCodigo(codigoTrabalhador.trim())
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.BAD_REQUEST, "Código de trabalhador não cadastrado"));
	}

	private void exigirDados(MaquinaRequestDTO dto) {
		if (dto == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados da máquina não informados");
		}
	}

	private BigDecimal intervaloOuPadrao(MaquinaRequestDTO dto) {
		return dto.intervaloSeg() == null ? INTERVALO_PADRAO_SEG : dto.intervaloSeg();
	}

	private void aplicarConfiguracoes(Maquina maquina, MaquinaRequestDTO dto) {
		maquina.setLimiteSuperproducao(dto.limiteSuperproducao());
		maquina.setManutencaoProgramadaEm(dto.manutencaoProgramadaEm());
		maquina.setAntecedenciaManutencaoDias(
				dto.antecedenciaManutencaoDias() == null ? 7 : dto.antecedenciaManutencaoDias());
	}
	
	/**
	 * Lista as máquinas cadastradas.
	 *
	 * @return máquinas disponíveis
	 */
	public List<MaquinaResponseDTO> findAll(){
		return repository.findAll()
				.stream()
				.map(MaquinaResponseDTO::fromEntity)
                .toList();
	}
}
