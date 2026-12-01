package com.industria.monitor.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.industria.monitor.dto.alerta.AcaoAlertaRequestDTO;
import com.industria.monitor.dto.alerta.AlertaResponseDTO;
import com.industria.monitor.service.AlertaService;

import jakarta.validation.Valid;

/**
 * Expõe operações de consulta e intervenção sobre alertas.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@RestController
@RequestMapping("/alertas")
public class AlertaController {

	private final AlertaService service;

	public AlertaController(AlertaService service) {
		this.service = service;
	}

	/**
	 * Lista os alertas registrados.
	 *
	 * @return resposta HTTP contendo os alertas
	 */
	@GetMapping
	public ResponseEntity<List<AlertaResponseDTO>> listar() {
		return ResponseEntity.ok(service.listar());
	}

	/**
	 * Aplica uma ação ao alerta usando o trabalhador autenticado como responsável.
	 *
	 * @param alertaId identificador do alerta
	 * @param dto ação e observações da intervenção
	 * @param authentication contexto do trabalhador autenticado
	 * @return resposta HTTP contendo o alerta atualizado
	 */
	@PatchMapping("/{alertaId}")
	public ResponseEntity<AlertaResponseDTO> aplicarAcao(
			@PathVariable Long alertaId,
			@RequestBody @Valid AcaoAlertaRequestDTO dto,
			Authentication authentication) {
		return ResponseEntity.ok(service.aplicarAcao(
				alertaId, dto.acao(), authentication.getName(), dto.observacoes()));
	}
}
