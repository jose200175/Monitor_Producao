package com.industria.monitor.integracao;

import java.io.IOException;

/**
 * Contrato genérico para fontes que entregam dados de leitura ao sistema.
 *
 * @param <T> formato de resultado produzido pela fonte
  
 */
@FunctionalInterface
public interface FonteLeitura<T> {

	/**
	 * Lê e converte os dados disponibilizados pela fonte.
	 *
	 * @return dados lidos no formato específico da implementação
	 * @throws IOException se ocorrer uma falha de leitura
	 */
	T ler() throws IOException;
}
