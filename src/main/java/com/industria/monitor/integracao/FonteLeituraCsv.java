package com.industria.monitor.integracao;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

import com.industria.monitor.importacao.ImportadorCsv;
import com.industria.monitor.importacao.ResultadoImportacao;
import com.industria.monitor.model.Maquina;

public final class FonteLeituraCsv implements FonteLeitura<ResultadoImportacao> {

	private final Path arquivo;
	private final Map<Long, Maquina> maquinas;

	public FonteLeituraCsv(Path arquivo, Map<Long, Maquina> maquinas) {
		this.arquivo = arquivo;
		this.maquinas = Map.copyOf(maquinas);
	}

	@Override
	public ResultadoImportacao ler() throws IOException {
		return ImportadorCsv.importar(arquivo, maquinas);
	}
}
