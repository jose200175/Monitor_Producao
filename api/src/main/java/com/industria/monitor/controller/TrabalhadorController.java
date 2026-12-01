package com.industria.monitor.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.industria.monitor.dto.trabalhador.TrabalhadorRequestDTO;
import com.industria.monitor.dto.trabalhador.TrabalhadorResponseDTO;
import com.industria.monitor.service.TrabalhadorService;

import jakarta.validation.Valid;

/**
 * Expõe operações administrativas de gestão de trabalhadores.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@RestController
@RequestMapping("/trabalhadores")
public class TrabalhadorController {

	private final TrabalhadorService service;

	public TrabalhadorController(TrabalhadorService service) {
		this.service = service;
	}

	/**
	 * Lista os trabalhadores cadastrados.
	 *
	 * @return trabalhadores disponíveis
	 */
	@GetMapping
	public List<TrabalhadorResponseDTO> listar() {
		return service.listar();
	}

	/**
	 * Cadastra um trabalhador.
	 *
	 * @param dto dados de cadastro
	 * @return resposta HTTP com o trabalhador criado
	 */
	@PostMapping
	public ResponseEntity<TrabalhadorResponseDTO> criar(@RequestBody @Valid TrabalhadorRequestDTO dto) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(dto));
	}

	/**
	 * Atualiza os dados de um trabalhador.
	 *
	 * @param id identificador do trabalhador
	 * @param dto dados atualizados
	 * @param authentication contexto do administrador autenticado
	 * @return trabalhador atualizado
	 */
	@PutMapping("/{id}")
	public TrabalhadorResponseDTO atualizar(
			@PathVariable Long id,
			@RequestBody @Valid TrabalhadorRequestDTO dto,
			Authentication authentication) {
		return service.atualizar(id, dto, authentication.getName());
	}

	/**
	 * Desativa um trabalhador sem remover seu histórico.
	 *
	 * @param id identificador do trabalhador
	 * @param authentication contexto do administrador autenticado
	 * @return trabalhador desativado
	 */
	@DeleteMapping("/{id}")
	public TrabalhadorResponseDTO excluir(
			@PathVariable Long id, Authentication authentication) {
		return service.alterarAtivo(id, false, authentication.getName());
	}

	/**
	 * Reativa um trabalhador.
	 *
	 * @param id identificador do trabalhador
	 * @param authentication contexto do administrador autenticado
	 * @return trabalhador ativado
	 */
	@PutMapping("/{id}/ativar")
	public TrabalhadorResponseDTO ativar(
			@PathVariable Long id, Authentication authentication) {
		return service.alterarAtivo(id, true, authentication.getName());
	}
}
