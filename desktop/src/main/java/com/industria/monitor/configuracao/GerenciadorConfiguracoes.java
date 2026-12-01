package com.industria.monitor.configuracao;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Fachada para as operações de persistência das configurações locais.
 *
  
 */
public final class GerenciadorConfiguracoes {

	private GerenciadorConfiguracoes() {
	}

	/**
	 * Persiste o snapshot no formato binário versionado.
	 *
	 * @param arquivo caminho do arquivo de destino
	 * @param configuracao dados a gravar
	 * @throws IOException se a gravação falhar
	 */
	public static void gravar(Path arquivo, ConfiguracaoMonitoramento configuracao) throws IOException {
		PersistenciaConfiguracoesBinarias.gravar(arquivo, configuracao);
	}

	/**
	 * Lê um snapshot binário e valida a sua versão.
	 *
	 * @param arquivo caminho do arquivo de origem
	 * @return configurações recuperadas
	 * @throws IOException se a leitura falhar
	 * @throws IllegalArgumentException se o arquivo estiver inválido ou não existir
	 */
	public static ConfiguracaoMonitoramento recuperar(Path arquivo) throws IOException {
		return PersistenciaConfiguracoesBinarias.recuperar(arquivo);
	}
}
