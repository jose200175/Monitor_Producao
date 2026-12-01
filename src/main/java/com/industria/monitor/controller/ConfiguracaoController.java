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

@RestController
@RequestMapping("/configuracoes")
public class ConfiguracaoController {

	private final ConfiguracaoService service;

	public ConfiguracaoController(ConfiguracaoService service) {
		this.service = service;
	}

	@GetMapping
	public ConfiguracaoMonitoramentoDTO buscar() {
		return service.buscar();
	}

	@PutMapping
	public ResponseEntity<ConfiguracaoMonitoramentoDTO> alterar(
			@RequestBody @Valid ConfiguracaoMonitoramentoDTO dto,
			Authentication authentication) {
		return ResponseEntity.ok(service.alterar(
				dto, authentication == null ? null : authentication.getName()));
	}
}
