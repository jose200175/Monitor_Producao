package com.industria.monitor;

import java.io.DataOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.industria.monitor.configuracao.ConfiguracaoMaquina;
import com.industria.monitor.configuracao.ConfiguracaoMonitoramento;
import com.industria.monitor.configuracao.PersistenciaConfiguracoesBinarias;

/**
 * Verifica o round-trip binário e a compatibilidade das versões do arquivo.
 *
  
 */
class ConfiguracoesBinariasTests {

	@TempDir
	Path tempDir;

	/**
	 * Confirma que a configuração e os limites das máquinas sobrevivem ao round-trip.
	 *
	 * @throws Exception se a criação, gravação ou leitura do arquivo falhar
	 */
	@Test
	void gravaERecuperaConfiguracoesUsandoStreamsDeDados() throws Exception {
		ConfiguracaoMonitoramento configuracao = new ConfiguracaoMonitoramento(
				300,
				60,
				java.util.List.of(new ConfiguracaoMaquina(
						7L, "Prensa", "peças/min", new BigDecimal("25.50"), new BigDecimal("60.00"),
						new BigDecimal("100.00"))));
		Path arquivo = tempDir.resolve("config").resolve("monitor.dat");

		PersistenciaConfiguracoesBinarias.gravar(arquivo, configuracao);
		ConfiguracaoMonitoramento recuperada =
				PersistenciaConfiguracoesBinarias.recuperar(arquivo);

		assertEquals(configuracao, recuperada);
		assertEquals(new BigDecimal("25.50"),
				recuperada.maquinas().get(0).limiteMinimo());
		assertEquals(new BigDecimal("100.00"),
				recuperada.maquinas().get(0).limiteSuperproducao());
	}

	/**
	 * Confirma que um formato futuro desconhecido é rejeitado.
	 *
	 * @throws Exception se não for possível preparar o arquivo de teste
	 */
	@Test
	void rejeitaVersaoIncompativel() throws Exception {
		Path arquivo = tempDir.resolve("versao.dat");
		try (DataOutputStream saida = new DataOutputStream(Files.newOutputStream(arquivo))) {
			saida.writeInt(PersistenciaConfiguracoesBinarias.ASSINATURA_ARQUIVO);
			saida.writeInt(PersistenciaConfiguracoesBinarias.VERSAO_ARQUIVO + 1);
		}

		assertThrows(IllegalArgumentException.class,
				() -> PersistenciaConfiguracoesBinarias.recuperar(arquivo));
	}

	/**
	 * Confirma a leitura de um arquivo legado sem limite de superprodução.
	 *
	 * @throws Exception se não for possível preparar o arquivo legado
	 */
	@Test
	void leArquivoVersaoUmSemLimiteDeSuperproducao() throws Exception {
		Path arquivo = tempDir.resolve("legado.dat");
		try (DataOutputStream saida = new DataOutputStream(Files.newOutputStream(arquivo))) {
			saida.writeInt(PersistenciaConfiguracoesBinarias.ASSINATURA_ARQUIVO);
			saida.writeInt(PersistenciaConfiguracoesBinarias.VERSAO_ARQUIVO - 1);
			saida.writeInt(300);
			saida.writeInt(60);
			saida.writeInt(1);
			saida.writeLong(7L);
			saida.writeUTF("Prensa");
			saida.writeUTF("peças/min");
			saida.writeUTF("25.50");
			saida.writeUTF("60.00");
		}

		ConfiguracaoMonitoramento recuperada = PersistenciaConfiguracoesBinarias.recuperar(arquivo);

		assertEquals(300, recuperada.janelaIndicadoresSegundos());
		assertNull(recuperada.maquinas().get(0).limiteSuperproducao());
	}
}
