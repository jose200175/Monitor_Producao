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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.industria.monitor.dto.maquina.MaquinaRequestDTO;
import com.industria.monitor.dto.maquina.MaquinaResponseDTO;
import com.industria.monitor.dto.maquina.IndicadorProducaoResponseDTO;
import com.industria.monitor.dto.common.AlterarIdRequestDTO;
import com.industria.monitor.dto.common.ResponsavelRequestDTO;
import com.industria.monitor.service.LeituraService;
import com.industria.monitor.service.MaquinaService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/maquinas")
public class MaquinaController {
	
	private MaquinaService service;
	private LeituraService leituraService;
	
	public MaquinaController(MaquinaService maquinaService, LeituraService leituraService) {
		this.service = maquinaService;
		this.leituraService = leituraService;
	}

	@PostMapping
	public ResponseEntity<MaquinaResponseDTO> cadastrarMaquina(@RequestBody @Valid MaquinaRequestDTO dto){
		MaquinaResponseDTO maquinaSalva = service.criarMaquina(dto);
		return ResponseEntity.status(HttpStatus.CREATED).body(maquinaSalva);
	}

	@PutMapping("/{maquinaId}")
	public ResponseEntity<MaquinaResponseDTO> atualizar(
			@PathVariable Long maquinaId,
			@RequestBody @Valid MaquinaRequestDTO dto,
			Authentication authentication) {
		MaquinaRequestDTO request = new MaquinaRequestDTO(
				dto.nome(), dto.unidade(), dto.limiteMin(), dto.intervaloSeg(),
				dto.limiteSuperproducao(), dto.manutencaoProgramadaEm(),
				dto.antecedenciaManutencaoDias(), authentication.getName(), dto.novoId());
		return ResponseEntity.ok(service.atualizar(maquinaId, request));
	}

	@PatchMapping("/{maquinaId}/id")
	public ResponseEntity<MaquinaResponseDTO> alterarId(
			@PathVariable Long maquinaId,
			@RequestBody @Valid AlterarIdRequestDTO dto,
			Authentication authentication) {
		return ResponseEntity.ok(service.alterarId(
				maquinaId, dto.novoId(), authentication.getName()));
	}

	@DeleteMapping("/{maquinaId}")
	public ResponseEntity<Void> excluir(
			@PathVariable Long maquinaId,
			@RequestBody @Valid ResponsavelRequestDTO dto,
			Authentication authentication) {
		service.excluir(maquinaId, authentication.getName());
		return ResponseEntity.noContent().build();
	}
	
	@GetMapping
	public ResponseEntity<List<MaquinaResponseDTO>> findAll(){
		return ResponseEntity.ok(service.findAll());
	}

	@GetMapping("/{maquinaId}/indicadores")
	public ResponseEntity<IndicadorProducaoResponseDTO> buscarIndicadores(
			@PathVariable Long maquinaId,
			@RequestParam(required = false) Integer periodoSegundos) {
		return ResponseEntity.ok(periodoSegundos == null
				? leituraService.buscarIndicadores(maquinaId)
				: leituraService.buscarIndicadores(maquinaId, periodoSegundos));
	}
}
