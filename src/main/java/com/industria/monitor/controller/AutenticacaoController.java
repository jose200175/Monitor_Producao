package com.industria.monitor.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.industria.monitor.dto.trabalhador.TrabalhadorResponseDTO;
import com.industria.monitor.service.TrabalhadorService;

@RestController
@RequestMapping("/auth")
public class AutenticacaoController {

	private final TrabalhadorService service;

	public AutenticacaoController(TrabalhadorService service) {
		this.service = service;
	}

	@GetMapping("/me")
	public TrabalhadorResponseDTO usuarioAtual(Authentication authentication) {
		return service.buscarPorCodigo(authentication.getName());
	}
}
