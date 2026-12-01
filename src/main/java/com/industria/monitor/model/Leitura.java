package com.industria.monitor.model;


import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.industria.monitor.util.HorarioAplicacao;

import org.springframework.data.annotation.CreatedDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name= "leituras", uniqueConstraints = {@UniqueConstraint(columnNames={"maquina_id", "inicio_intervalo", "fim_intervalo"})})
public class Leitura implements Serializable {
	
	private static final long serialVersionUID = 1L;
	
	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
	
	@ManyToOne
	@JoinColumn( name = "maquina_id")
	private Maquina maquina;

	@ManyToOne
	@JoinColumn(name = "responsavel_edicao_id")
	private Trabalhador responsavelEdicao;
	
	@Column(name = "inicio_intervalo", nullable = false)
    private LocalDateTime inicioIntervalo;

	@Column(name = "fim_intervalo", nullable = false)
    private LocalDateTime fimIntervalo;
	
	@Column(name = "quantidade", nullable = false)
	private BigDecimal quantidade;
	
	@Column(name = "unidade", nullable = false)
	private String unidade;

	@Column(name = "chave_evento", nullable = false, unique = true, length = 64)
	private String chaveEvento;
	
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

	public Trabalhador getResponsavelEdicao() {
		return responsavelEdicao;
	}

	public void setResponsavelEdicao(Trabalhador responsavelEdicao) {
		this.responsavelEdicao = responsavelEdicao;
	}

	public LocalDateTime getInicioIntervalo() {
		return inicioIntervalo;
	}

	public void setInicioIntervalo(LocalDateTime inicioIntervalo) {
		this.inicioIntervalo = inicioIntervalo;
	}

	public LocalDateTime getFimIntervalo() {
		return fimIntervalo;
	}

	public void setFimIntervalo(LocalDateTime fimIntervalo) {
		this.fimIntervalo = fimIntervalo;
	}

	public BigDecimal getQuantidade() {
		return quantidade;
	}

	public void setQuantidade(BigDecimal quantidade) {
		this.quantidade = quantidade;
	}

	public String getUnidade() {
		return unidade;
	}

	public void setUnidade(String unidade) {
		this.unidade = unidade;
	}

	public String getChaveEvento() {
		return chaveEvento;
	}

	public void setChaveEvento(String chaveEvento) {
		this.chaveEvento = chaveEvento;
	}

	public LocalDateTime getCriadoEm() {
		return criadoEm;
	}

	public void setCriadoEm(LocalDateTime criadoEm) {
		this.criadoEm = criadoEm;
	}
}
