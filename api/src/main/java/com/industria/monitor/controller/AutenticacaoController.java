package com.industria.monitor.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.industria.monitor.dto.trabalhador.TrabalhadorResponseDTO;
import com.industria.monitor.service.TrabalhadorService;

/**
 * Expõe os dados associados à sessão autenticada.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@RestController
@RequestMapping("/auth")
public class AutenticacaoController {

	private final TrabalhadorService service;

	public AutenticacaoController(TrabalhadorService service) {
		this.service = service;
	}

	/**
	 * Retorna os dados do trabalhador autenticado.
	 *
	 * @param authentication contexto da sessão autenticada
	 * @return dados do trabalhador atual
	 */
	@GetMapping("/me")
	public TrabalhadorResponseDTO usuarioAtual(Authentication authentication) {
		return service.buscarPorCodigo(authentication.getName());
	}
}
