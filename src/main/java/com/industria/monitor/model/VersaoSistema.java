package com.industria.monitor.model;

import java.time.LocalDateTime;
import com.industria.monitor.util.HorarioAplicacao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "versoes_sistema")
public class VersaoSistema {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 200)
	private String descricao;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private LocalDateTime criadoEm;

	@Column(name = "snapshot_json", nullable = false, columnDefinition = "TEXT")
	private String snapshotJson;

	@PrePersist
	void onCreate() {
		if (criadoEm == null) {
			criadoEm = HorarioAplicacao.agora();
		}
	}

	public Long getId() {
		return id;
	}

	public String getDescricao() {
		return descricao;
	}

	public void setDescricao(String descricao) {
		this.descricao = descricao;
	}

	public LocalDateTime getCriadoEm() {
		return criadoEm;
	}

	public String getSnapshotJson() {
		return snapshotJson;
	}

	public void setSnapshotJson(String snapshotJson) {
		this.snapshotJson = snapshotJson;
	}
}
