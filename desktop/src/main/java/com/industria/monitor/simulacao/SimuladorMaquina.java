package com.industria.monitor.simulacao;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.industria.monitor.client.MonitorApiClient;
import com.industria.monitor.dto.leitura.LeituraRequestDTO;
import com.industria.monitor.dto.maquina.MaquinaRequestDTO;
import com.industria.monitor.dto.maquina.MaquinaResponseDTO;
import com.industria.monitor.util.HorarioAplicacao;

/**
 * Gera leituras industriais reproduzíveis e envia ciclos para a API.
 *
  
 */
public class SimuladorMaquina implements AutoCloseable {

	public static final int TOTAL_LEITURAS_SINTETICAS = 100;
	public static final long INTERVALO_ENVIO_SEGUNDOS = 60;
	public static final long SEMENTE = 2026L;
	private static final BigDecimal LIMITE_MINIMO = BigDecimal.TEN;
	private static final BigDecimal LIMITE_SUPERPRODUCAO = BigDecimal.valueOf(15);
	private static final String UNIDADE = "peças/min";
	private static final Logger LOGGER = Logger.getLogger(SimuladorMaquina.class.getName());

	private final MonitorApiClient api;
	private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(task -> {
		Thread thread = new Thread(task, "simulador-maquina");
		thread.setDaemon(true);
		return thread;
	});
	private final Random randomAoVivo = new Random(SEMENTE);
	private volatile boolean executando;
	private ScheduledFuture<?> tarefa;

	/**
	 * Cria um simulador associado ao cliente da API.
	 *
	 * @param api cliente autenticado usado para consultar e cadastrar máquinas e leituras
	 */
	public SimuladorMaquina(MonitorApiClient api) {
		this.api = api;
	}

	/**
	 * Localiza ou cadastra as máquinas necessárias aos cenários e configura limites ausentes.
	 *
	 * @return mapa imutável de máquinas por cenário
	 * @throws IOException se a API rejeitar ou não completar uma requisição
	 * @throws InterruptedException se a thread for interrompida durante a comunicação
	 */
	public synchronized Map<CenarioSimulacao, MaquinaResponseDTO> garantirMaquinas()
			throws IOException, InterruptedException {
		Map<CenarioSimulacao, MaquinaResponseDTO> maquinas = new EnumMap<>(CenarioSimulacao.class);
		List<MaquinaResponseDTO> cadastradas = api.listarMaquinas();
		for (CenarioSimulacao cenario : CenarioSimulacao.values()) {
			MaquinaResponseDTO maquina = null;
			for (MaquinaResponseDTO cadastrada : cadastradas) {
				if (cadastrada.nome().equals(cenario.nomeMaquina())) {
					maquina = cadastrada;
					break;
				}
			}
			if (maquina == null) {
				maquina = cenario == CenarioSimulacao.SUPERPRODUCAO
						? api.cadastrarMaquina(new MaquinaRequestDTO(
								cenario.nomeMaquina(),
								UNIDADE,
								LIMITE_MINIMO,
								BigDecimal.valueOf(INTERVALO_ENVIO_SEGUNDOS),
								LIMITE_SUPERPRODUCAO,
								null,
								7))
						: api.cadastrarMaquina(new MaquinaRequestDTO(
								cenario.nomeMaquina(),
								UNIDADE,
								LIMITE_MINIMO,
								BigDecimal.valueOf(INTERVALO_ENVIO_SEGUNDOS)));
			} else if (cenario == CenarioSimulacao.SUPERPRODUCAO
					&& maquina.limiteSuperproducao() == null) {
				maquina = api.atualizarMaquina(maquina.id(), new MaquinaRequestDTO(
						maquina.nome(),
						maquina.unidade(),
						maquina.limiteMin(),
						maquina.intervaloSeg(),
						LIMITE_SUPERPRODUCAO,
						maquina.manutencaoProgramadaEm(),
						maquina.antecedenciaManutencaoDias()));
			}
			maquinas.put(cenario, maquina);
		}
		return Map.copyOf(maquinas);
	}

	/**
	 * Gera 100 leituras sintéticas com semente determinística.
	 *
	 * @param maquinas máquinas que representam todos os cenários
	 * @return leituras ordenadas por início de intervalo e máquina
	 * @throws IllegalArgumentException se faltar uma máquina ou um limite necessário
	 */
	public List<LeituraSimulada> gerarConjuntoDe100(Map<CenarioSimulacao, MaquinaResponseDTO> maquinas) {
		validarMaquinas(maquinas);
		LocalDateTime referencia = HorarioAplicacao.agora().withNano(0);
		Random random = new Random(SEMENTE);
		List<LeituraSimulada> leituras = new ArrayList<>(TOTAL_LEITURAS_SINTETICAS);
		int sequencia = 1;

		int indiceCenario = 0;
		for (CenarioSimulacao cenario : CenarioSimulacao.values()) {
			MaquinaResponseDTO maquina = maquinas.get(cenario);
			int quantidadeDoCenario = TOTAL_LEITURAS_SINTETICAS / CenarioSimulacao.values().length
					+ (indiceCenario++ < TOTAL_LEITURAS_SINTETICAS % CenarioSimulacao.values().length ? 1 : 0);
			for (int indice = 0; indice < quantidadeDoCenario; indice++) {
				LocalDateTime fim = referencia.minusSeconds(
						(long) (quantidadeDoCenario - indice - 1) * INTERVALO_ENVIO_SEGUNDOS);
				BigDecimal quantidade = quantidadeSintetica(
						cenario, maquina.limiteMin(), maquina.limiteSuperproducao(), random);
				leituras.add(new LeituraSimulada(
						String.format("SIM-%06d", sequencia++),
						maquina.id(),
						cenario,
						fim.minusSeconds(INTERVALO_ENVIO_SEGUNDOS),
						fim,
						quantidade,
						maquina.unidade()));
			}
		}
		leituras.sort(Comparator.comparing(LeituraSimulada::inicioIntervalo)
				.thenComparing(LeituraSimulada::maquinaId));
		return List.copyOf(leituras);
	}

	/**
	 * Gera e exporta o CSV bruto, incluindo a coluna de cenário.
	 *
	 * @param maquinas máquinas dos cenários
	 * @param arquivo caminho do CSV de destino
	 * @return caminho absoluto do arquivo gravado
	 * @throws IOException se a gravação falhar
	 * @throws IllegalArgumentException se a configuração das máquinas for inválida
	 */
	public Path exportarConjuntoDe100(Map<CenarioSimulacao, MaquinaResponseDTO> maquinas, Path arquivo)
			throws IOException {
		return exportarConjuntoDe100(gerarConjuntoDe100(maquinas), arquivo);
	}

	/**
	 * Exporta um conjunto previamente gerado no formato bruto.
	 *
	 * @param leituras conjunto de leituras sintéticas
	 * @param arquivo caminho do CSV de destino
	 * @return caminho absoluto do arquivo gravado
	 * @throws IOException se a gravação falhar
	 * @throws IllegalArgumentException se o conjunto não tiver exatamente 100 leituras
	 */
	public Path exportarConjuntoDe100(List<LeituraSimulada> leituras, Path arquivo)
			throws IOException {
		return exportarCsv(leituras, arquivo, true);
	}

	/**
	 * Exporta as mesmas leituras sem metadados de cenário, prontas para importação.
	 *
	 * @param leituras conjunto de leituras sintéticas
	 * @param arquivo caminho do CSV de destino
	 * @return caminho absoluto do arquivo gravado
	 * @throws IOException se a gravação falhar
	 * @throws IllegalArgumentException se o conjunto não tiver exatamente 100 leituras
	 */
	public Path exportarConjuntoTratado(List<LeituraSimulada> leituras, Path arquivo)
			throws IOException {
		return exportarCsv(leituras, arquivo, false);
	}

	private Path exportarCsv(List<LeituraSimulada> leituras, Path arquivo, boolean incluirCenario)
			throws IOException {
		if (leituras == null || leituras.size() != TOTAL_LEITURAS_SINTETICAS) {
			throw new IllegalArgumentException(
					"O conjunto sintético deve conter exatamente " + TOTAL_LEITURAS_SINTETICAS + " leituras.");
		}
		Path destino = arquivo.toAbsolutePath().normalize();
		Path diretorio = destino.getParent();
		if (diretorio != null) {
			Files.createDirectories(diretorio);
		}

		List<String> linhas = new ArrayList<>(leituras.size() + 1);
		linhas.add(incluirCenario
				? "chave_evento,maquina_id,cenario,inicio_intervalo,fim_intervalo,quantidade,unidade"
				: "chave_evento,maquina_id,inicio_intervalo,fim_intervalo,quantidade,unidade");
		leituras.stream()
				.map(leitura -> incluirCenario ? leitura.toCsvBruto() : leitura.toCsvTratado())
				.forEach(linhas::add);
		Files.write(destino, linhas, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
		return destino;
	}

	/**
	 * Inicia o envio periódico dos cenários com produção ativa.
	 *
	 * @param maquinas máquinas associadas aos cenários
	 * @param aoEnviar callback não nulo chamado após cada envio bem-sucedido
	 * @param aoFalhar callback não nulo chamado quando um ciclo de envio apresenta falhas
	 * @throws IllegalArgumentException se faltar uma máquina necessária
	 * @throws IllegalStateException se o simulador já estiver em execução
	 */
	public synchronized void iniciar(
			Map<CenarioSimulacao, MaquinaResponseDTO> maquinas,
			Consumer<String> aoEnviar,
			Consumer<Exception> aoFalhar) {
		validarMaquinas(maquinas);
		if (executando) {
			throw new IllegalStateException("O simulador já está em execução");
		}
		executando = true;
		tarefa = executor.scheduleAtFixedRate(
				() -> enviarCiclo(maquinas, aoEnviar, aoFalhar),
				0,
				INTERVALO_ENVIO_SEGUNDOS,
				TimeUnit.SECONDS);
	}

	/**
	 * Cancela o envio periódico sem encerrar o executor.
	 */
	public synchronized void parar() {
		executando = false;
		if (tarefa != null) {
			tarefa.cancel(true);
			tarefa = null;
		}
	}

	/**
	 * Informa se o envio periódico está ativo.
	 *
	 * @return {@code true} quando o simulador está enviando leituras
	 */
	public boolean isExecutando() {
		return executando;
	}

	private void enviarCiclo(
			Map<CenarioSimulacao, MaquinaResponseDTO> maquinas,
			Consumer<String> aoEnviar,
			Consumer<Exception> aoFalhar) {
		Exception falha = null;
		for (CenarioSimulacao cenario : List.of(
				CenarioSimulacao.PRODUCAO_NORMAL,
				CenarioSimulacao.BAIXA_PRODUCAO,
				CenarioSimulacao.SUPERPRODUCAO)) {
			if (!executando || Thread.currentThread().isInterrupted()) {
				return;
			}
			try {
				LeituraSimulada leitura = gerarLeituraAoVivo(cenario, maquinas.get(cenario));
				api.cadastrarLeitura(leitura.toRequest());
				aoEnviar.accept("Leitura " + leitura.chaveEvento() + " enviada para "
						+ maquinas.get(cenario).nome());
			} catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
				return;
			} catch (IOException exception) {
				LOGGER.log(Level.WARNING, "Falha ao enviar leitura simulada do cenário " + cenario, exception);
				if (falha == null) {
					falha = exception;
				} else {
					falha.addSuppressed(exception);
				}
			}
		}
		if (falha != null) {
			aoFalhar.accept(falha);
		}
	}

	private synchronized LeituraSimulada gerarLeituraAoVivo(
			CenarioSimulacao cenario, MaquinaResponseDTO maquina) {
		LocalDateTime fim = HorarioAplicacao.agora().withNano(0);
		String chaveEvento = "LIVE-" + cenario.name() + "-" + UUID.randomUUID();
		return new LeituraSimulada(
				chaveEvento,
				maquina.id(),
				cenario,
				fim.minusSeconds(INTERVALO_ENVIO_SEGUNDOS),
				fim,
				quantidadeSintetica(
						cenario, maquina.limiteMin(), maquina.limiteSuperproducao(), randomAoVivo),
				maquina.unidade());
	}

	private BigDecimal quantidadeSintetica(
			CenarioSimulacao cenario,
			BigDecimal limiteMinimo,
			BigDecimal limiteSuperproducao,
			Random random) {
		if (cenario == CenarioSimulacao.BAIXA_PRODUCAO) {
			return limiteMinimo.divide(BigDecimal.valueOf(4));
		}
		if (cenario == CenarioSimulacao.SUPERPRODUCAO) {
			return limiteSuperproducao.add(BigDecimal.ONE);
		}
		return limiteMinimo.add(BigDecimal.valueOf(5 + random.nextInt(6)));
	}

	private void validarMaquinas(Map<CenarioSimulacao, MaquinaResponseDTO> maquinas) {
		for (CenarioSimulacao cenario : CenarioSimulacao.values()) {
			MaquinaResponseDTO maquina = maquinas.get(cenario);
			if (maquina == null || maquina.id() == null || maquina.limiteMin() == null
					|| maquina.unidade() == null || maquina.unidade().isBlank()) {
				throw new IllegalArgumentException("Máquina inválida para o cenário " + cenario);
			}
			if (cenario == CenarioSimulacao.SUPERPRODUCAO && maquina.limiteSuperproducao() == null) {
				throw new IllegalArgumentException("Configure o limite de superprodução para a máquina simulada");
			}
		}
	}

	/**
	 * Para o simulador e encerra seu executor.
	 */
	@Override
	public void close() {
		parar();
		executor.shutdownNow();
	}

	/**
	 * Leitura produzida para um intervalo de um cenário simulado.
	 *
	 * @param chaveEvento identificador único do evento
	 * @param maquinaId identificador da máquina de origem
	 * @param cenario cenário que originou a leitura
	 * @param inicioIntervalo início do período medido
	 * @param fimIntervalo fim do período medido
	 * @param quantidade produção observada
	 * @param unidade unidade da quantidade
	 */
	public record LeituraSimulada(
			String chaveEvento,
			Long maquinaId,
			CenarioSimulacao cenario,
			LocalDateTime inicioIntervalo,
			LocalDateTime fimIntervalo,
			BigDecimal quantidade,
			String unidade) {

		/**
		 * Converte a leitura simulada para o contrato de entrada da API.
		 *
		 * @return DTO pronto para cadastro de leitura
		 */
		public LeituraRequestDTO toRequest() {
			return new LeituraRequestDTO(
					maquinaId, inicioIntervalo, fimIntervalo, quantidade, unidade, chaveEvento);
		}

		private String toCsvBruto() {
			return String.join(",",
					escaparCsv(chaveEvento),
					maquinaId.toString(),
					cenario.name(),
					inicioIntervalo.toString(),
					fimIntervalo.toString(),
					quantidade.toPlainString(),
					escaparCsv(unidade));
		}

		private String toCsvTratado() {
			return String.join(",",
					escaparCsv(chaveEvento),
					maquinaId.toString(),
					inicioIntervalo.toString(),
					fimIntervalo.toString(),
					quantidade.toPlainString(),
					escaparCsv(unidade));
		}

		private static String escaparCsv(String valor) {
			return "\"" + valor.replace("\"", "\"\"") + "\"";
		}
	}
}
