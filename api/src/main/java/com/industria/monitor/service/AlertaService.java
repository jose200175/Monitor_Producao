package com.industria.monitor.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.industria.monitor.dto.alerta.AlertaResponseDTO;
import com.industria.monitor.model.Alerta;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.enums.AcaoAlerta;
import com.industria.monitor.model.enums.EstadoAlerta;
import com.industria.monitor.model.enums.TipoRegra;
import com.industria.monitor.repository.AlertaRepository;
import com.industria.monitor.repository.TrabalhadorRepository;

/**
 * Abre alertas de produção e registra as intervenções realizadas pelos trabalhadores.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@Service
public class AlertaService {

	private final AlertaRepository repository;
	private final TrabalhadorRepository trabalhadorRepository;
	private final VersaoSistemaService versaoService;

	public AlertaService(
			AlertaRepository repository,
			TrabalhadorRepository trabalhadorRepository,
			VersaoSistemaService versaoService) {
		this.repository = repository;
		this.trabalhadorRepository = trabalhadorRepository;
		this.versaoService = versaoService;
	}

	/**
	 * Abre um alerta se ainda não houver alerta ativo da mesma regra para a máquina.
	 *
	 * @param maquina máquina monitorada
	 * @param tipoRegra regra que foi violada
	 */
	@Transactional
	public void abrirSeNecessario(Maquina maquina, TipoRegra tipoRegra) {
		List<Alerta> ativos = repository.findByMaquinaAndTipoRegraAndEstadoNot(
				maquina, tipoRegra, EstadoAlerta.RESOLVIDO);
		if (!ativos.isEmpty()) {
			return;
		}

		Alerta alerta = new Alerta();
		alerta.setMaquina(maquina);
		alerta.setTipoRegra(tipoRegra);
		alerta.setEstado(EstadoAlerta.ABERTO);
		repository.save(alerta);
	}

	/**
	 * Lista os alertas registrados.
	 *
	 * @return alertas do sistema
	 */
	@Transactional(readOnly = true)
	public List<AlertaResponseDTO> listar() {
		return repository.findAll().stream()
				.map(AlertaResponseDTO::fromEntity)
				.toList();
	}

	/**
	 * Registra a ação do trabalhador e atualiza o estado do alerta.
	 *
	 * @param alertaId identificador do alerta
	 * @param acao ação a aplicar
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @param observacoes observações da intervenção
	 * @return alerta atualizado
	 * @throws ResponseStatusException se o alerta, trabalhador ou ação forem inválidos
	 */
	@Transactional
	public AlertaResponseDTO aplicarAcao(
			Long alertaId, AcaoAlerta acao, String codigoTrabalhador, String observacoes) {
		Alerta alerta = repository.findById(alertaId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alerta não encontrado"));
		if (codigoTrabalhador == null || codigoTrabalhador.isBlank()) {
			throw new ResponseStatusException(
					HttpStatus.BAD_REQUEST, "Informe o código do trabalhador responsável");
		}
		Trabalhador responsavel = trabalhadorRepository.findByCodigo(codigoTrabalhador.trim())
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.BAD_REQUEST, "Código de trabalhador não cadastrado"));

		if (acao == AcaoAlerta.RECONHECER) {
			if (alerta.getEstado() != EstadoAlerta.ABERTO) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Apenas alertas abertos podem ser reconhecidos");
			}
			versaoService.criarAntesDeAlteracao("Antes de reconhecer o alerta " + alertaId);
			alerta.setEstado(EstadoAlerta.RECONHECIDO);
		} else if (acao == AcaoAlerta.COLOCAR_EM_MANUTENCAO) {
			exigirObservacoes(observacoes);
			if (alerta.getEstado() == EstadoAlerta.RESOLVIDO) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alerta já está resolvido");
			}
			versaoService.criarAntesDeAlteracao("Antes de colocar o alerta " + alertaId + " em manutenção");
			alerta.setEstado(EstadoAlerta.EM_MANUTENCAO);
		} else if (acao == AcaoAlerta.RESOLVER) {
			exigirObservacoes(observacoes);
			if (alerta.getEstado() == EstadoAlerta.RESOLVIDO) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alerta já está resolvido");
			}
			versaoService.criarAntesDeAlteracao("Antes de resolver o alerta " + alertaId);
			alerta.setEstado(EstadoAlerta.RESOLVIDO);
		}
		alerta.setResponsavel(responsavel);
		alerta.setObservacoes(observacoes == null || observacoes.isBlank() ? null : observacoes.trim());

		return AlertaResponseDTO.fromEntity(alerta);
	}

	private void exigirObservacoes(String observacoes) {
		if (observacoes == null || observacoes.isBlank()) {
			throw new ResponseStatusException(
					HttpStatus.BAD_REQUEST, "Informe as observações da intervenção");
		}
	}
}
