package com.industria.monitor.configuracao;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

/**
 * Mantém em memória os parâmetros de monitoramento atualmente ativos na API.
 *
  
 */
@Component
public class ConfiguracaoMonitoramentoRuntime {

	public static final int LIMITE_AUSENCIA_PADRAO_SEGUNDOS = 60;

	private final AtomicReference<Duration> janelaIndicadores =
			new AtomicReference<>(Duration.ofMinutes(1));
	private volatile int limiteAusenciaSegundos = LIMITE_AUSENCIA_PADRAO_SEGUNDOS;

	/**
	 * Retorna a janela de cálculo ativa.
	 *
	 * @return janela atual como duração
	 */
	public Duration getJanelaIndicadores() {
		return janelaIndicadores.get();
	}

	/**
	 * Retorna a janela de cálculo em segundos.
	 *
	 * @return duração atual em segundos
	 */
	public int getJanelaIndicadoresSegundos() {
		return (int) janelaIndicadores.get().getSeconds();
	}

	/**
	 * Atualiza a janela de cálculo.
	 *
	 * @param segundos nova duração, em segundos
	 * @throws IllegalArgumentException se o valor não for positivo
	 */
	public synchronized void setJanelaIndicadoresSegundos(int segundos) {
		if (segundos <= 0) {
			throw new IllegalArgumentException("A janela de indicadores deve ser maior que zero.");
		}
		janelaIndicadores.set(Duration.ofSeconds(segundos));
	}

	/**
	 * Retorna o tempo de ausência atualmente configurado.
	 *
	 * @return limite de ausência em segundos
	 */
	public int getLimiteAusenciaSegundos() {
		return limiteAusenciaSegundos;
	}

	/**
	 * Atualiza o limite de ausência usado pelo monitoramento.
	 *
	 * @param segundos novo limite, em segundos
	 * @throws IllegalArgumentException se o valor não for positivo
	 */
	public synchronized void setLimiteAusenciaSegundos(int segundos) {
		if (segundos <= 0) {
			throw new IllegalArgumentException("O limite de ausência deve ser maior que zero.");
		}
		limiteAusenciaSegundos = segundos;
	}
}
