package com.industria.monitor.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.industria.monitor.dto.configuracao.ConfiguracaoMonitoramentoDTO;
import com.industria.monitor.service.ConfiguracaoService;

import jakarta.validation.Valid;

/**
 * Expõe consulta e atualização das configurações de monitoramento.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@RestController
@RequestMapping("/configuracoes")
public class ConfiguracaoController {

	private final ConfiguracaoService service;

	public ConfiguracaoController(ConfiguracaoService service) {
		this.service = service;
	}

	/**
	 * Consulta as configurações atuais.
	 *
	 * @return configuração de monitoramento e limites das máquinas
	 */
	@GetMapping
	public ConfiguracaoMonitoramentoDTO buscar() {
		return service.buscar();
	}

	/**
	 * Atualiza as configurações usando a identidade autenticada como responsável.
	 *
	 * @param dto configurações desejadas
	 * @param authentication contexto do trabalhador autenticado
	 * @return resposta HTTP com a configuração aplicada
	 */
	@PutMapping
	public ResponseEntity<ConfiguracaoMonitoramentoDTO> alterar(
			@RequestBody @Valid ConfiguracaoMonitoramentoDTO dto,
			Authentication authentication) {
		return ResponseEntity.ok(service.alterar(
				dto, authentication == null ? null : authentication.getName()));
	}
}
