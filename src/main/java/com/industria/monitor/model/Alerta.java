package com.industria.monitor.model;


import java.io.Serializable;
import java.time.LocalDateTime;
import com.industria.monitor.util.HorarioAplicacao;

import org.springframework.data.annotation.CreatedDate;

import com.industria.monitor.model.enums.EstadoAlerta;
import com.industria.monitor.model.enums.TipoRegra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name= "alertas")
public class Alerta implements Serializable {
	
	private static final long serialVersionUID = 1L;
	
	public Alerta() {
	}

	public Alerta(Long id, Maquina maquina, TipoRegra tipoRegra, EstadoAlerta estado, LocalDateTime criadoEm) {
		this.id = id;
		this.maquina = maquina;
		this.tipoRegra = tipoRegra;
		this.estado = estado;
		this.criadoEm = criadoEm;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
	
	@ManyToOne
	@JoinColumn( name = "maquina_id", nullable = false)
	private Maquina maquina;
	
	@Enumerated(EnumType.STRING)
	@Column(name="tipo_regra", nullable = false)
	private TipoRegra tipoRegra;
	
	@Enumerated(EnumType.STRING)
	@Column(name ="estado_alerta", nullable = false)
	private EstadoAlerta estado;

	@ManyToOne
	@JoinColumn(name = "responsavel_id")
	private Trabalhador responsavel;

	@Column(name = "observacoes", columnDefinition = "TEXT")
	private String observacoes;
	
	@CreatedDate
	@Column(name="criado_em", nullable= false, updatable = false)
	private LocalDateTime criadoEm;

	@PrePersist
	protected void onCreate() {
	    this.criadoEm = HorarioAplicacao.agora();
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Maquina getMaquina() {
		return maquina;
	}

	public void setMaquina(Maquina maquina) {
		this.maquina = maquina;
	}

	public TipoRegra getTipoRegra() {
		return tipoRegra;
	}

	public void setTipoRegra(TipoRegra tipoRegra) {
		this.tipoRegra = tipoRegra;
	}

	public EstadoAlerta getEstado() {
		return estado;
	}

	public void setEstado(EstadoAlerta estado) {
		this.estado = estado;
	}

	public Trabalhador getResponsavel() {
		return responsavel;
	}

	public void setResponsavel(Trabalhador responsavel) {
		this.responsavel = responsavel;
	}

	public String getObservacoes() {
		return observacoes;
	}

	public void setObservacoes(String observacoes) {
		this.observacoes = observacoes;
	}

	public LocalDateTime getCriadoEm() {
		return criadoEm;
	}

	public void setCriadoEm(LocalDateTime criadoEm) {
		this.criadoEm = criadoEm;
	}
}

