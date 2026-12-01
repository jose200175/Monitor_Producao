package com.industria.monitor.integracao;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

import com.industria.monitor.importacao.ImportadorCsv;
import com.industria.monitor.importacao.ResultadoImportacao;
import com.industria.monitor.model.Maquina;

/**
 * Adapta um arquivo CSV à interface comum de fontes de leitura.
 *
  
 */
public final class FonteLeituraCsv implements FonteLeitura<ResultadoImportacao> {

	private final Path arquivo;
	private final Map<Long, Maquina> maquinas;

	/**
	 * Cria uma fonte CSV com o arquivo e o catálogo de máquinas disponíveis.
	 *
	 * @param arquivo arquivo de entrada
	 * @param maquinas máquinas indexadas por ID para validar cada linha
	 */
	public FonteLeituraCsv(Path arquivo, Map<Long, Maquina> maquinas) {
		this.arquivo = arquivo;
		this.maquinas = Map.copyOf(maquinas);
	}

	/**
	 * Importa o arquivo e separa leituras válidas de registros rejeitados.
	 *
	 * @return resultado da importação
	 * @throws IOException se o arquivo não puder ser lido
	 * @throws IllegalArgumentException se o cabeçalho ou algum parâmetro for inválido
	 */
	@Override
	public ResultadoImportacao ler() throws IOException {
		return ImportadorCsv.importar(arquivo, maquinas);
	}
}
