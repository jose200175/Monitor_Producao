package com.industria.monitor.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.industria.monitor.configuracao.ConfiguracaoMaquina;
import com.industria.monitor.configuracao.ConfiguracaoMonitoramentoRuntime;
import com.industria.monitor.dto.configuracao.ConfiguracaoMonitoramentoDTO;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.repository.MaquinaRepository;
import com.industria.monitor.repository.TrabalhadorRepository;

/**
 * Consulta e atualiza os parâmetros globais e os limites das máquinas.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@Service
public class ConfiguracaoService {

	private final ConfiguracaoMonitoramentoRuntime configuracao;
	private final MaquinaRepository maquinaRepository;
	private final TrabalhadorRepository trabalhadorRepository;
	private final VersaoSistemaService versaoService;

	public ConfiguracaoService(
			ConfiguracaoMonitoramentoRuntime configuracao,
			MaquinaRepository maquinaRepository,
			TrabalhadorRepository trabalhadorRepository,
			VersaoSistemaService versaoService) {
		this.configuracao = configuracao;
		this.maquinaRepository = maquinaRepository;
		this.trabalhadorRepository = trabalhadorRepository;
		this.versaoService = versaoService;
	}

	/**
	 * Retorna as configurações globais e os limites atualmente definidos para cada máquina.
	 *
	 * @return configuração vigente do monitoramento
	 */
	@Transactional(readOnly = true)
	public ConfiguracaoMonitoramentoDTO buscar() {
		return new ConfiguracaoMonitoramentoDTO(
				configuracao.getJanelaIndicadoresSegundos(),
				configuracao.getLimiteAusenciaSegundos(),
				maquinaRepository.findAll().stream()
						.map(ConfiguracaoService::paraConfiguracaoMaquina)
						.toList());
	}

	/**
	 * Valida e aplica configurações, criando uma versão antes de alterações efetivas.
	 *
	 * @param dto configuração desejada
	 * @param codigoResponsavel código do trabalhador responsável pelas alterações nas máquinas
	 * @return configuração após a atualização
	 * @throws ResponseStatusException se a configuração, trabalhador ou máquina forem inválidos
	 */
	@Transactional
	public ConfiguracaoMonitoramentoDTO alterar(ConfiguracaoMonitoramentoDTO dto, String codigoResponsavel) {
		if (dto == null || dto.janelaIndicadoresSegundos() == null
				|| dto.janelaIndicadoresSegundos() <= 0
				|| (dto.limiteAusenciaSegundos() != null && dto.limiteAusenciaSegundos() <= 0)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Configurações inválidas");
		}

		int novaJanela = dto.janelaIndicadoresSegundos();
		int novoLimiteAusencia = dto.limiteAusenciaSegundos() == null
				? configuracao.getLimiteAusenciaSegundos()
				: dto.limiteAusenciaSegundos();
		Map<Long, Maquina> maquinas = validarMaquinas(dto.maquinas());
		Map<Long, ConfiguracaoMaquina> desejadas = new HashMap<>();
		if (dto.maquinas() != null) {
			dto.maquinas().forEach(item -> desejadas.put(item.maquinaId(), item));
		}
		Trabalhador responsavel = null;
		if (!desejadas.isEmpty()) {
			if (codigoResponsavel == null || codigoResponsavel.isBlank()) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Informe o trabalhador responsável pelas configurações das máquinas");
			}
			responsavel = trabalhadorRepository.findByCodigo(codigoResponsavel.trim())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
							"Código de trabalhador não cadastrado"));
		}

		boolean alterou = novaJanela != configuracao.getJanelaIndicadoresSegundos()
				|| novoLimiteAusencia != configuracao.getLimiteAusenciaSegundos()
				|| maquinas.entrySet().stream().anyMatch(entry ->
						configuracaoAlterada(entry.getValue(), desejadas.get(entry.getKey())));
		if (alterou) {
			versaoService.criarAntesDeAlteracao("Antes de alterar configurações do monitoramento");
			configuracao.setJanelaIndicadoresSegundos(novaJanela);
			configuracao.setLimiteAusenciaSegundos(novoLimiteAusencia);
			for (Maquina maquina : maquinas.values()) {
				ConfiguracaoMaquina desejada = desejadas.get(maquina.getId());
				if (desejada == null || !configuracaoAlterada(maquina, desejada)) {
					continue;
				}
				maquina.setNome(desejada.nome().trim());
				maquina.setUnidade(desejada.unidade().trim());
				maquina.setLimiteMin(desejada.limiteMinimo());
				maquina.setIntervaloSeg(desejada.intervaloSegundos());
				maquina.setLimiteSuperproducao(desejada.limiteSuperproducao());
				maquina.setResponsavelEdicao(responsavel);
			}
			maquinaRepository.saveAll(maquinas.values());
		}
		return buscar();
	}

	private Map<Long, Maquina> validarMaquinas(List<ConfiguracaoMaquina> configuracoes) {
		if (configuracoes == null) {
			return Map.of();
		}
		Set<Long> ids = new HashSet<>();
		Map<Long, Maquina> maquinas = new HashMap<>();
		for (ConfiguracaoMaquina item : configuracoes) {
			if (item == null || item.maquinaId() == null || item.maquinaId() <= 0
					|| item.nome() == null || item.nome().isBlank()
					|| item.unidade() == null || item.unidade().isBlank()
					|| item.limiteMinimo() == null || item.limiteMinimo().signum() <= 0
					|| item.intervaloSegundos() == null
					|| item.intervaloSegundos().compareTo(BigDecimal.ONE) < 0
					|| (item.limiteSuperproducao() != null && item.limiteSuperproducao().signum() <= 0)
					|| !ids.add(item.maquinaId())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Configuração inválida ou duplicada para máquina");
			}
		}

		maquinaRepository.findAllById(ids).forEach(maquina -> maquinas.put(maquina.getId(), maquina));
		if (maquinas.size() != ids.size()) {
			Set<Long> ausentes = new HashSet<>(ids);
			ausentes.removeAll(maquinas.keySet());
			throw new ResponseStatusException(HttpStatus.NOT_FOUND,
					"Máquina não encontrada para configuração: " + ausentes);
		}

		return maquinas;
	}

	private static boolean configuracaoAlterada(Maquina maquina, ConfiguracaoMaquina desejada) {
		return !Objects.equals(maquina.getNome(), desejada.nome().trim())
				|| !Objects.equals(maquina.getUnidade(), desejada.unidade().trim())
				|| !mesmoValor(maquina.getLimiteMin(), desejada.limiteMinimo())
				|| !mesmoValor(maquina.getIntervaloSeg(), desejada.intervaloSegundos())
				|| !mesmoValor(maquina.getLimiteSuperproducao(), desejada.limiteSuperproducao());
	}

	private static boolean mesmoValor(BigDecimal atual, BigDecimal desejado) {
		return atual == null ? desejado == null : desejado != null && atual.compareTo(desejado) == 0;
	}

	private static ConfiguracaoMaquina paraConfiguracaoMaquina(Maquina maquina) {
		return new ConfiguracaoMaquina(
				maquina.getId(),
				maquina.getNome(),
				maquina.getUnidade(),
				maquina.getLimiteMin(),
				maquina.getIntervaloSeg(),
				maquina.getLimiteSuperproducao());
	}
}
