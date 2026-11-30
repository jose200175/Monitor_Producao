package com.industria.monitor.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.industria.monitor.dto.leitura.LeituraRequestDTO;
import com.industria.monitor.dto.leitura.LeituraResponseDTO;
import com.industria.monitor.dto.common.AlterarIdRequestDTO;
import com.industria.monitor.dto.common.ResponsavelRequestDTO;
import com.industria.monitor.service.LeituraService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/leituras")
public class LeituraController {
	
	private LeituraService service;
	
	public LeituraController(LeituraService service) {
		this.service = service;
	}
	
	@PostMapping
	public ResponseEntity<LeituraResponseDTO> cadastrarLeitura(@RequestBody @Valid LeituraRequestDTO dto){
		LeituraResponseDTO leituraSalva = service.cadastrarLeitura(dto);
		return ResponseEntity.status(HttpStatus.CREATED).body(leituraSalva);
	}

	@PutMapping("/{leituraId}")
	public ResponseEntity<LeituraResponseDTO> atualizarLeitura(
			@PathVariable Long leituraId,
			@RequestBody @Valid LeituraRequestDTO dto,
			Authentication authentication) {
		LeituraRequestDTO request = new LeituraRequestDTO(
				dto.maquinaId(), dto.inicioIntervalo(), dto.fimIntervalo(), dto.quantidade(),
				dto.unidade(), dto.chaveEvento(), authentication.getName(), dto.novoId());
		return ResponseEntity.ok(service.atualizar(leituraId, request));
	}

	@PatchMapping("/{leituraId}/id")
	public ResponseEntity<LeituraResponseDTO> alterarId(
			@PathVariable Long leituraId,
			@RequestBody @Valid AlterarIdRequestDTO dto,
			Authentication authentication) {
		return ResponseEntity.ok(service.alterarId(
				leituraId, dto.novoId(), authentication.getName()));
	}

	@DeleteMapping("/{leituraId}")
	public ResponseEntity<Void> excluir(
			@PathVariable Long leituraId,
			@RequestBody @Valid ResponsavelRequestDTO dto,
			Authentication authentication) {
		service.excluir(leituraId, authentication.getName());
		return ResponseEntity.noContent().build();
	}
	
	@GetMapping("/maquina/{maquinaId}")
	public ResponseEntity<List<LeituraResponseDTO>> buscarLeiturasMaquina(
			@PathVariable Long maquinaId,
			@RequestParam(required = false) Integer periodoSegundos) {
		return ResponseEntity.ok(periodoSegundos == null
				? service.findByMaquinaId(maquinaId)
				: service.findByMaquinaId(maquinaId, periodoSegundos));
	}
}
