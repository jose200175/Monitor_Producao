package com.industria.monitor.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.industria.monitor.dto.trabalhador.TrabalhadorRequestDTO;
import com.industria.monitor.dto.trabalhador.TrabalhadorResponseDTO;
import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.enums.PerfilTrabalhador;
import com.industria.monitor.repository.TrabalhadorRepository;

/**
 * Gerencia trabalhadores, credenciais e restrições administrativas.
 *
  
 */
@Service
public class TrabalhadorService {

	private static final int SENHA_MINIMA = 12;

	private final TrabalhadorRepository repository;
	private final PasswordEncoder passwordEncoder;

	public TrabalhadorService(TrabalhadorRepository repository, PasswordEncoder passwordEncoder) {
		this.repository = repository;
		this.passwordEncoder = passwordEncoder;
	}

	/**
	 * Lista os trabalhadores em ordem alfabética pelo código.
	 *
	 * @return trabalhadores cadastrados
	 */
	@Transactional(readOnly = true)
	public List<TrabalhadorResponseDTO> listar() {
		return repository.findAll().stream()
				.sorted((primeiro, segundo) -> primeiro.getCodigo().compareToIgnoreCase(segundo.getCodigo()))
				.map(TrabalhadorResponseDTO::fromEntity)
				.toList();
	}

	/**
	 * Busca um trabalhador pelo código.
	 *
	 * @param codigo código do trabalhador
	 * @return dados do trabalhador
	 * @throws ResponseStatusException se o trabalhador não existir
	 */
	@Transactional(readOnly = true)
	public TrabalhadorResponseDTO buscarPorCodigo(String codigo) {
		return TrabalhadorResponseDTO.fromEntity(buscarEntidadePorCodigo(codigo));
	}

	/**
	 * Cria um trabalhador e armazena a senha codificada.
	 *
	 * @param dto dados do trabalhador
	 * @return trabalhador cadastrado
	 * @throws ResponseStatusException se a senha for inválida ou o código já estiver cadastrado
	 */
	@Transactional
	public TrabalhadorResponseDTO criar(TrabalhadorRequestDTO dto) {
		validarSenha(dto.senha(), true);
		if (repository.existsByCodigo(dto.codigo().trim())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "O código do trabalhador já está cadastrado");
		}
		Trabalhador trabalhador = new Trabalhador();
		trabalhador.setCodigo(dto.codigo().trim());
		trabalhador.setNome(dto.nome().trim());
		trabalhador.setSenhaHash(passwordEncoder.encode(dto.senha()));
		trabalhador.setPerfil(dto.perfil());
		trabalhador.setAtivo(dto.ativo() == null || dto.ativo());
		return TrabalhadorResponseDTO.fromEntity(repository.save(trabalhador));
	}

	/**
	 * Atualiza os dados do trabalhador respeitando as proteções do último administrador.
	 *
	 * @param id identificador do trabalhador
	 * @param dto dados atualizados
	 * @param codigoSolicitante código do administrador que solicitou a alteração
	 * @return trabalhador atualizado
	 * @throws ResponseStatusException se o trabalhador não existir ou a alteração violar uma regra de acesso
	 */
	@Transactional
	public TrabalhadorResponseDTO atualizar(Long id, TrabalhadorRequestDTO dto, String codigoSolicitante) {
		Trabalhador trabalhador = repository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trabalhador não encontrado"));
		if (!trabalhador.getCodigo().equalsIgnoreCase(dto.codigo().trim())
				&& repository.existsByCodigo(dto.codigo().trim())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "O código do trabalhador já está cadastrado");
		}
		if (dto.senha() != null && !dto.senha().isBlank()) {
			validarSenha(dto.senha(), false);
			trabalhador.setSenhaHash(passwordEncoder.encode(dto.senha()));
		}

		boolean proprioUsuario = trabalhador.getCodigo().equalsIgnoreCase(codigoSolicitante);
		PerfilTrabalhador perfilNovo = dto.perfil();
		boolean ativoNovo = dto.ativo() == null ? trabalhador.isAtivo() : dto.ativo();
		validarUltimoAdmin(trabalhador, perfilNovo, ativoNovo);
		if (proprioUsuario && (perfilNovo != PerfilTrabalhador.ADMIN || !ativoNovo)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Não é permitido remover ou desativar o próprio acesso administrativo");
		}

		trabalhador.setCodigo(dto.codigo().trim());
		trabalhador.setNome(dto.nome().trim());
		trabalhador.setPerfil(perfilNovo);
		trabalhador.setAtivo(ativoNovo);
		return TrabalhadorResponseDTO.fromEntity(repository.save(trabalhador));
	}

	/**
	 * Ativa ou desativa um trabalhador, sem permitir remover o último administrador ativo.
	 *
	 * @param id identificador do trabalhador
	 * @param ativo indica se a conta deve ficar ativa
	 * @param codigoSolicitante código do administrador que solicitou a alteração
	 * @return trabalhador atualizado
	 * @throws ResponseStatusException se o trabalhador não existir ou a alteração violar uma regra de acesso
	 */
	@Transactional
	public TrabalhadorResponseDTO alterarAtivo(Long id, boolean ativo, String codigoSolicitante) {
		Trabalhador trabalhador = repository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trabalhador não encontrado"));
		if (trabalhador.getCodigo().equalsIgnoreCase(codigoSolicitante) && !ativo) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Não é permitido desativar a própria conta");
		}
		validarUltimoAdmin(trabalhador, trabalhador.getPerfil(), ativo);
		trabalhador.setAtivo(ativo);
		return TrabalhadorResponseDTO.fromEntity(repository.save(trabalhador));
	}

	private void validarUltimoAdmin(Trabalhador trabalhador, PerfilTrabalhador novoPerfil, boolean novoAtivo) {
		boolean eraAdminAtivo = trabalhador.getPerfil() == PerfilTrabalhador.ADMIN && trabalhador.isAtivo();
		boolean deixaraDeSerAdminAtivo = novoPerfil != PerfilTrabalhador.ADMIN || !novoAtivo;
		if (eraAdminAtivo && deixaraDeSerAdminAtivo
				&& repository.countByPerfilAndAtivoTrue(PerfilTrabalhador.ADMIN) <= 1) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Não é possível remover o último administrador ativo");
		}
	}

	private Trabalhador buscarEntidadePorCodigo(String codigo) {
		return repository.findByCodigo(codigo)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trabalhador não encontrado"));
	}

	private void validarSenha(String senha, boolean obrigatoria) {
		if (senha == null || senha.isBlank()) {
			if (obrigatoria) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe uma senha");
			}
			return;
		}
		if (senha.length() < SENHA_MINIMA) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"A senha deve conter pelo menos " + SENHA_MINIMA + " caracteres");
		}
	}
}
