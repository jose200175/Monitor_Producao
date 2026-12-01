package com.industria.monitor.configuracao;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

@Component
public class ConfiguracaoMonitoramentoRuntime {

	public static final int LIMITE_AUSENCIA_PADRAO_SEGUNDOS = 60;

	private final AtomicReference<Duration> janelaIndicadores =
			new AtomicReference<>(Duration.ofMinutes(1));
	private volatile int limiteAusenciaSegundos = LIMITE_AUSENCIA_PADRAO_SEGUNDOS;

	public Duration getJanelaIndicadores() {
		return janelaIndicadores.get();
	}

	public int getJanelaIndicadoresSegundos() {
		return (int) janelaIndicadores.get().getSeconds();
	}

	public synchronized void setJanelaIndicadoresSegundos(int segundos) {
		if (segundos <= 0) {
			throw new IllegalArgumentException("A janela de indicadores deve ser maior que zero.");
		}
		janelaIndicadores.set(Duration.ofSeconds(segundos));
	}

	public int getLimiteAusenciaSegundos() {
		return limiteAusenciaSegundos;
	}

	public synchronized void setLimiteAusenciaSegundos(int segundos) {
		if (segundos <= 0) {
			throw new IllegalArgumentException("O limite de ausência deve ser maior que zero.");
		}
		limiteAusenciaSegundos = segundos;
	}
}
