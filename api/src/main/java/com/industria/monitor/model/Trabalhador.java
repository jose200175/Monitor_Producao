package com.industria.monitor.model;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.industria.monitor.model.enums.PerfilTrabalhador;

@Entity
@Table(name = "trabalhadores")
public class Trabalhador implements Serializable {

	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "codigo", nullable = false, unique = true, length = 40)
	private String codigo;

	@Column(name = "nome", nullable = false, length = 120)
	private String nome;

	@Column(name = "senha_hash", length = 100)
	private String senhaHash;

	@jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
	@Column(name = "perfil", nullable = false, length = 20)
	private PerfilTrabalhador perfil = PerfilTrabalhador.TRABALHADOR;

	@Column(name = "ativo", nullable = false)
	private boolean ativo = true;

	public Long getId() {
		return id;
	}

	public String getCodigo() {
		return codigo;
	}

	public void setCodigo(String codigo) {
		this.codigo = codigo;
	}

	public String getNome() {
		return nome;
	}

	public void setNome(String nome) {
		this.nome = nome;
	}

	public String getSenhaHash() {
		return senhaHash;
	}

	public void setSenhaHash(String senhaHash) {
		this.senhaHash = senhaHash;
	}

	public PerfilTrabalhador getPerfil() {
		return perfil;
	}

	public void setPerfil(PerfilTrabalhador perfil) {
		this.perfil = perfil;
	}

	public boolean isAtivo() {
		return ativo;
	}

	public void setAtivo(boolean ativo) {
		this.ativo = ativo;
	}
}
