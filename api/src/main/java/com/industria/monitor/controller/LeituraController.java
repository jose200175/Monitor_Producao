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

/**
 * Expõe operações HTTP de cadastro, consulta e manutenção de leituras.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@RestController
@RequestMapping("/leituras")
public class LeituraController {
	
	private LeituraService service;
	
	public LeituraController(LeituraService service) {
		this.service = service;
	}
	
	/**
	 * Cadastra uma leitura de produção.
	 *
	 * @param dto dados da leitura
	 * @return resposta HTTP com a leitura criada
	 */
	@PostMapping
	public ResponseEntity<LeituraResponseDTO> cadastrarLeitura(@RequestBody @Valid LeituraRequestDTO dto){
		LeituraResponseDTO leituraSalva = service.cadastrarLeitura(dto);
		return ResponseEntity.status(HttpStatus.CREATED).body(leituraSalva);
	}

	/**
	 * Atualiza os dados da leitura usando o trabalhador autenticado como responsável.
	 *
	 * @param leituraId identificador da leitura
	 * @param dto dados atualizados
	 * @param authentication contexto do trabalhador autenticado
	 * @return resposta HTTP com a leitura atualizada
	 */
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

	/**
	 * Altera o identificador da leitura usando o trabalhador autenticado como responsável.
	 *
	 * @param leituraId identificador atual
	 * @param dto novo identificador
	 * @param authentication contexto do trabalhador autenticado
	 * @return resposta HTTP com a leitura atualizada
	 */
	@PatchMapping("/{leituraId}/id")
	public ResponseEntity<LeituraResponseDTO> alterarId(
			@PathVariable Long leituraId,
			@RequestBody @Valid AlterarIdRequestDTO dto,
			Authentication authentication) {
		return ResponseEntity.ok(service.alterarId(
				leituraId, dto.novoId(), authentication.getName()));
	}

	/**
	 * Exclui a leitura usando a identidade autenticada.
	 *
	 * @param leituraId identificador da leitura
	 * @param dto corpo exigido pelo contrato de exclusão
	 * @param authentication contexto do trabalhador autenticado
	 * @return resposta HTTP sem conteúdo
	 */
	@DeleteMapping("/{leituraId}")
	public ResponseEntity<Void> excluir(
			@PathVariable Long leituraId,
			@RequestBody @Valid ResponsavelRequestDTO dto,
			Authentication authentication) {
		service.excluir(leituraId, authentication.getName());
		return ResponseEntity.noContent().build();
	}
	
	/**
	 * Lista leituras da máquina, opcionalmente limitadas a uma janela recente.
	 *
	 * @param maquinaId identificador da máquina
	 * @param periodoSegundos tamanho opcional da janela em segundos
	 * @return resposta HTTP contendo as leituras
	 */
	@GetMapping("/maquina/{maquinaId}")
	public ResponseEntity<List<LeituraResponseDTO>> buscarLeiturasMaquina(
			@PathVariable Long maquinaId,
			@RequestParam(required = false) Integer periodoSegundos) {
		return ResponseEntity.ok(periodoSegundos == null
				? service.findByMaquinaId(maquinaId)
				: service.findByMaquinaId(maquinaId, periodoSegundos));
	}
}
