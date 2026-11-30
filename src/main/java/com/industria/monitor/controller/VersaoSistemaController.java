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

@RestController
@RequestMapping("/versoes")
public class VersaoSistemaController {

	private final VersaoSistemaService service;

	public VersaoSistemaController(VersaoSistemaService service) {
		this.service = service;
	}

	@GetMapping
	public List<VersaoSistemaResponseDTO> listar() {
		return service.listar();
	}

	@PostMapping("/{versaoId}/restaurar")
	public ResponseEntity<Void> restaurar(
			@PathVariable Long versaoId,
			@RequestBody @Valid ResponsavelRequestDTO responsavel,
			Authentication authentication) {
		service.restaurar(versaoId, authentication.getName());
		return ResponseEntity.noContent().build();
	}
}
