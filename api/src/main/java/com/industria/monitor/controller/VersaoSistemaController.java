package com.industria.monitor.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.industria.monitor.dto.common.ResponsavelRequestDTO;
import com.industria.monitor.dto.versao.VersaoSistemaResponseDTO;
import com.industria.monitor.service.VersaoSistemaService;

import jakarta.validation.Valid;

/**
 * Expõe consulta e restauração de versões do sistema.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@RestController
@RequestMapping("/versoes")
public class VersaoSistemaController {

	private final VersaoSistemaService service;

	public VersaoSistemaController(VersaoSistemaService service) {
		this.service = service;
	}

	/**
	 * Lista as versões disponíveis.
	 *
	 * @return versões registradas
	 */
	@GetMapping
	public List<VersaoSistemaResponseDTO> listar() {
		return service.listar();
	}

	/**
	 * Restaura uma versão usando a identidade autenticada como responsável.
	 *
	 * @param versaoId identificador da versão
	 * @param responsavel corpo exigido pelo contrato de restauração
	 * @param authentication contexto do trabalhador autenticado
	 * @return resposta HTTP sem conteúdo
	 */
	@PostMapping("/{versaoId}/restaurar")
	public ResponseEntity<Void> restaurar(
			@PathVariable Long versaoId,
			@RequestBody @Valid ResponsavelRequestDTO responsavel,
			Authentication authentication) {
		service.restaurar(versaoId, authentication.getName());
		return ResponseEntity.noContent().build();
	}
}
