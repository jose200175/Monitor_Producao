package com.industria.monitor.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.JWindow;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import com.industria.monitor.client.MonitorApiClient;
import com.industria.monitor.configuracao.ConfiguracaoMonitoramento;
import com.industria.monitor.configuracao.GerenciadorConfiguracoes;
import com.industria.monitor.dto.alerta.AlertaResponseDTO;
import com.industria.monitor.dto.configuracao.ConfiguracaoMonitoramentoDTO;
import com.industria.monitor.dto.versao.VersaoSistemaResponseDTO;
import com.industria.monitor.dto.leitura.LeituraRequestDTO;
import com.industria.monitor.dto.leitura.LeituraResponseDTO;
import com.industria.monitor.dto.maquina.IndicadorProducaoResponseDTO;
import com.industria.monitor.dto.maquina.MaquinaRequestDTO;
import com.industria.monitor.dto.maquina.MaquinaResponseDTO;
import com.industria.monitor.dto.trabalhador.TrabalhadorRequestDTO;
import com.industria.monitor.dto.trabalhador.TrabalhadorResponseDTO;
import com.industria.monitor.exportacao.ExportadorCsv;
import com.industria.monitor.importacao.LinhaRejeitada;
import com.industria.monitor.importacao.ResultadoImportacao;
import com.industria.monitor.integracao.FonteLeituraCsv;
import com.industria.monitor.integracao.FonteLeituraSimulacao;
import com.industria.monitor.model.Maquina;
import com.industria.monitor.model.enums.AcaoAlerta;
import com.industria.monitor.model.enums.EstadoAlerta;
import com.industria.monitor.util.HorarioAplicacao;
import com.industria.monitor.model.enums.PerfilTrabalhador;
import com.industria.monitor.model.enums.StatusProducao;
import com.industria.monitor.model.enums.TipoRegra;
import com.industria.monitor.simulacao.CenarioSimulacao;
import com.industria.monitor.simulacao.SimuladorMaquina;

public class MonitorDashboard extends JFrame {

	private static final Logger LOGGER = Logger.getLogger(MonitorDashboard.class.getName());
	private static final Color NAVY = new Color(20, 33, 54);
	private static final Color BLUE = new Color(37, 99, 235);
	private static final Color CANVAS = new Color(244, 247, 251);
	private static final Color MUTED = new Color(105, 119, 139);
	private static final Color BORDER = new Color(225, 231, 239);
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
	private static final DateTimeFormatter REQUEST_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
	private static final DecimalFormat NUMBER_FORMAT = new DecimalFormat(
			"#,##0.##", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("pt-BR")));

	private final MonitorApiClient api;
	private final SimuladorMaquina simulador;
	private final Runnable logoutAction;
	private final CardLayout pageLayout = new CardLayout();
	private final JPanel pages = new JPanel(pageLayout);
	private final DefaultTableModel overviewModel = tableModel("Máquina", "Produção / 1 min", "Limite", "Unidade", "Situação");
	private final DefaultTableModel machineModel = tableModel(
			"ID", "Máquina", "Unidade", "Limite mínimo", "Intervalo (s)",
			"Limite superprodução", "Manutenção", "Aviso (dias)", "Editado por", "Situação");
	private final DefaultTableModel alertModel = tableModel(
			"ID", "Máquina", "Regra", "Estado", "Criado em", "Responsável", "Observações");
	private final DefaultTableModel historyModel = tableModel(
			"ID", "Chave do evento", "Início do intervalo", "Fim do intervalo",
			"Quantidade", "Unidade", "Recebido em", "Editado por");
	private final DefaultTableModel rejectedImportModel = tableModel("Linha", "Conteúdo", "Motivo");
	private final DefaultTableModel workerModel = tableModel("ID", "Código", "Nome", "Perfil", "Acesso");
	private final List<JButton> navigationButtons = new ArrayList<>();
	private final JTable overviewTable = createTable(overviewModel, 4);
	private final JTable machineTable = createTable(machineModel, 9);
	private final JTable alertTable = createTable(alertModel, 3);
	private final JTable historyTable = createTable(historyModel, -1);
	private final JTable workerTable = createTable(workerModel, -1);
	private final JComboBox<MaquinaResponseDTO> historyMachine = new JComboBox<>();
	private final GraficoIndicadores graficoIndicadores = new GraficoIndicadores();
	private final GraficoHistorico graficoHistorico = new GraficoHistorico();
	private final JLabel machineCount = new JLabel("—");
	private final JLabel normalCount = new JLabel("—");
	private final JLabel attentionCount = new JLabel("—");
	private final JLabel activeAlertCount = new JLabel("—");
	private final JLabel connectionStatus = new JLabel("Conectando à API…");
	private final JLabel lastUpdated = new JLabel("Aguardando primeira atualização");
	private final JButton refreshButton = new JButton("Atualizar agora");
	private final JButton logoutButton = new JButton("Sair");
	private final JLabel alertPeriodHint =
			new JLabel("Alertas ativos sempre visíveis; resolvidos filtrados pelo período");
	private final JButton clearOverviewPanelButton = new JButton("Limpar painel");
	private final JButton clearMachinesPanelButton = new JButton("Limpar painel");
	private final JButton clearAlertsPanelButton = new JButton("Limpar painel");
	private final JButton clearHistoryPanelButton = new JButton("Limpar painel");
	private final JButton clearImportPanelButton = new JButton("Limpar painel");
	private final JButton addWorkerButton = new JButton("Cadastrar trabalhador");
	private final JButton editWorkerButton = new JButton("Editar trabalhador");
	private final JButton toggleWorkerButton = new JButton("Ativar/Desativar");
	private final JButton addMachineButton = new JButton("＋  Cadastrar máquina");
	private final JButton addReadingButton = new JButton("＋  Registrar leitura");
	private final JButton acknowledgeButton = new JButton("Reconhecer alerta");
	private final JButton resolveButton = new JButton("Resolver alerta");
	private final JButton maintenanceButton = new JButton("Colocar em manutenção");
	private final JButton editMachineButton = new JButton("Editar máquina");
	private final JButton deleteMachineButton = new JButton("Excluir máquina");
	private final JButton editReadingButton = new JButton("Editar leitura");
	private final JButton deleteReadingButton = new JButton("Excluir leitura");
	private final JButton historyRefreshButton = new JButton("Consultar histórico");
	private final JButton exportReadingsButton = new JButton("Exportar leituras CSV");
	private final JButton exportIndicatorsButton = new JButton("Exportar indicadores CSV");
	private final JButton simulationButton = new JButton("Iniciar simulação");
	private final JButton generateDatasetButton = new JButton("Gerar CSV com 100 leituras");
	private final JButton importCsvButton = new JButton("Importar leituras CSV");
	private final JButton saveConfigButton = new JButton("Salvar configurações");
	private final JButton loadConfigButton = new JButton("Restaurar configurações");
	private final JButton applyWindowButton = new JButton("Aplicar configurações");
	private final JButton restoreVersionButton = new JButton("Restaurar versão");
	private final JComboBox<VersaoSistemaResponseDTO> versionSelector = new JComboBox<>();
	private final JComboBox<PeriodoExibicao> overviewPeriodSelector =
			new JComboBox<>(PeriodoExibicao.values());
	private final JComboBox<PeriodoExibicao> machinesPeriodSelector =
			new JComboBox<>(PeriodoExibicao.values());
	private final JComboBox<PeriodoExibicao> alertsPeriodSelector =
			new JComboBox<>(PeriodoExibicao.values());
	private final JComboBox<PeriodoExibicao> historyPeriodSelector =
			new JComboBox<>(PeriodoExibicao.values());
	private final JTextField windowField = formField("60");
	private final JTextField absenceField = formField("60");
	private final JLabel simulationStatus = new JLabel("Simulação parada");
	private final JLabel datasetStatus = new JLabel("Dataset ainda não gerado");
	private final JLabel historyChartTitle = sectionTitle("Quantidade por intervalo");
	private final JLabel overviewChartTitle = sectionTitle("Produção x limite mínimo — janela de 1 minuto");
	private final LocalDateTime iniciouEm = HorarioAplicacao.agora();
	private boolean preparandoSimulacao;
	private boolean atualizandoOpcoesDeMaquinas;
	private List<MaquinaResponseDTO> machines = List.of();
	private List<AlertaResponseDTO> alerts = List.of();
	private List<IndicadorProducaoResponseDTO> overviewIndicators = List.of();
	private List<IndicadorProducaoResponseDTO> machineIndicators = List.of();
	private List<TrabalhadorResponseDTO> workers = List.of();
	private boolean connectionErrorShown;
	private boolean refreshInProgress;
	private boolean alertSnapshotLoaded;
	private final Set<Long> knownAlertIds = new HashSet<>();
	private final Set<SwingWorker<?, ?>> activeWorkers = new HashSet<>();
	private PeriodoExibicao overviewPeriodo = PeriodoExibicao.ULTIMO_MINUTO;
	private PeriodoExibicao machinesPeriodo = PeriodoExibicao.ULTIMO_MINUTO;
	private PeriodoExibicao alertsPeriodo = PeriodoExibicao.ULTIMO_MINUTO;
	private PeriodoExibicao historyPeriodo = PeriodoExibicao.ULTIMO_MINUTO;
	private String currentPage = "overview";
	private JWindow alertPopup;
	private Timer alertBlinkTimer;
	private Timer alertDismissTimer;
	private final Timer refreshTimer = new Timer(10000, event -> {
		atualizarPainel();
		if ("history".equals(currentPage)) {
			carregarHistorico();
		}
	});

	public MonitorDashboard(MonitorApiClient api) {
		this(api, () -> {});
	}

	public MonitorDashboard(MonitorApiClient api, Runnable logoutAction) {
		this.api = api;
		this.logoutAction = logoutAction;
		this.simulador = new SimuladorMaquina(api);
		setTitle("Monitor de Produção");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setMinimumSize(new Dimension(1000, 680));
		setSize(1320, 820);
		setLocationRelativeTo(null);
		getContentPane().setBackground(CANVAS);
		setLayout(new BorderLayout());
		add(buildSidebar(), BorderLayout.WEST);
		add(buildMainContent(), BorderLayout.CENTER);

		refreshButton.addActionListener(event -> atualizarPainel());
		logoutButton.addActionListener(event -> encerrarSessao());
		clearOverviewPanelButton.addActionListener(event -> limparPainel("overview"));
		clearMachinesPanelButton.addActionListener(event -> limparPainel("machines"));
		clearAlertsPanelButton.addActionListener(event -> limparPainel("alerts"));
		clearHistoryPanelButton.addActionListener(event -> limparPainel("history"));
		clearImportPanelButton.addActionListener(event -> limparPainel("import"));
		addWorkerButton.addActionListener(event -> cadastrarTrabalhador());
		editWorkerButton.addActionListener(event -> editarTrabalhadorSelecionado());
		toggleWorkerButton.addActionListener(event -> alternarAtivoTrabalhadorSelecionado());
		addMachineButton.addActionListener(event -> abrirCadastroMaquina());
		addReadingButton.addActionListener(event -> abrirRegistroLeitura());
		acknowledgeButton.addActionListener(event -> executarAcaoAlerta(AcaoAlerta.RECONHECER));
		resolveButton.addActionListener(event -> executarAcaoAlerta(AcaoAlerta.RESOLVER));
		maintenanceButton.addActionListener(
				event -> executarAcaoAlerta(AcaoAlerta.COLOCAR_EM_MANUTENCAO));
		editMachineButton.addActionListener(event -> editarMaquinaSelecionada());
		deleteMachineButton.addActionListener(event -> excluirMaquinaSelecionada());
		editReadingButton.addActionListener(event -> editarLeituraSelecionada());
		deleteReadingButton.addActionListener(event -> excluirLeituraSelecionada());
		restoreVersionButton.addActionListener(event -> restaurarVersaoSelecionada());
		simulationButton.addActionListener(event -> alternarSimulacao());
		generateDatasetButton.addActionListener(event -> gerarDataset());
		exportReadingsButton.addActionListener(event -> exportarLeituras());
		exportIndicatorsButton.addActionListener(event -> exportarIndicadores());
		importCsvButton.addActionListener(event -> importarLeiturasCsv());
		saveConfigButton.addActionListener(event -> salvarConfiguracoes());
		loadConfigButton.addActionListener(event -> restaurarConfiguracoes());
		applyWindowButton.addActionListener(event -> aplicarJanelaIndicadores());
		configurarSeletorPeriodo(overviewPeriodSelector, periodo -> {
			overviewPeriodo = periodo;
			atualizarTextosPeriodos();
			atualizarPainel();
		});
		configurarSeletorPeriodo(machinesPeriodSelector, periodo -> {
			machinesPeriodo = periodo;
			atualizarTextosPeriodos();
			atualizarPainel();
		});
		configurarSeletorPeriodo(alertsPeriodSelector, periodo -> {
			alertsPeriodo = periodo;
			atualizarTextosPeriodos();
			atualizarPainel();
		});
		configurarSeletorPeriodo(historyPeriodSelector, periodo -> {
			historyPeriodo = periodo;
			atualizarTituloGraficoHistorico();
			carregarHistorico();
		});
		historyMachine.addActionListener(event -> {
			if (!atualizandoOpcoesDeMaquinas) {
				atualizarBotaoExportarLeituras();
				graficoHistorico.setLeituras(List.of());
				historyModel.setRowCount(0);
				atualizarTituloGraficoHistorico();
				carregarHistorico();
			}
		});
		alertTable.getSelectionModel().addListSelectionListener(event -> atualizarBotoesAlerta());
		machineTable.getSelectionModel().addListSelectionListener(event -> atualizarBotaoEditarMaquina());
		historyTable.getSelectionModel().addListSelectionListener(event -> atualizarBotaoEditarLeitura());
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent event) {
				pararAtualizacoes();
			}
		});
		atualizarTextosPeriodos();
		refreshTimer.start();
		atualizarPainel();
		carregarJanelaIndicadores();
	}

	private JPanel buildSidebar() {
		JPanel sidebar = new JPanel(new BorderLayout(0, 24));
		sidebar.setBackground(new Color(236, 241, 247));
		sidebar.setPreferredSize(new Dimension(230, 0));
		sidebar.setBorder(BorderFactory.createEmptyBorder(28, 16, 20, 16));

		JPanel brand = new JPanel(new BorderLayout(0, 4));
		brand.setOpaque(false);
		JLabel mark = new JLabel("  MP  ", SwingConstants.CENTER);
		mark.setOpaque(true);
		mark.setBackground(BLUE);
		mark.setForeground(Color.WHITE);
		mark.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
		mark.setPreferredSize(new Dimension(54, 46));
		JLabel title = new JLabel("MONITOR");
		title.setForeground(NAVY);
		title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
		JLabel subtitle = new JLabel("PRODUÇÃO INDUSTRIAL");
		subtitle.setForeground(MUTED);
		subtitle.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 9));
		JPanel brandText = new JPanel(new GridLayout(2, 1, 0, 2));
		brandText.setOpaque(false);
		brandText.add(title);
		brandText.add(subtitle);
		brand.add(mark, BorderLayout.WEST);
		brand.add(brandText, BorderLayout.CENTER);

		JPanel navigation = new JPanel(new GridLayout(0, 1, 0, 8));
		navigation.setOpaque(false);
		navigation.setBorder(BorderFactory.createEmptyBorder(14, 0, 0, 0));
		navigation.add(navButton("  Visão geral", "overview", true));
		navigation.add(navButton("  Máquinas", "machines", false));
		navigation.add(navButton("  Alertas", "alerts", false));
		navigation.add(navButton("  Histórico", "history", false));
		navigation.add(navButton("  Simulação", "simulation", false));
		navigation.add(navButton("  Importação CSV", "import", false));
		navigation.add(navButton("  Configurações", "config", false));
		if (api.isAdmin()) {
			navigation.add(navButton("  Trabalhadores", "workers", false));
		}

		JPanel sideContent = new JPanel(new BorderLayout());
		sideContent.setOpaque(false);
		JLabel section = new JLabel("  OPERAÇÃO");
		section.setForeground(MUTED);
		section.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
		sideContent.add(section, BorderLayout.NORTH);
		sideContent.add(navigation, BorderLayout.CENTER);

		JPanel footer = new JPanel(new BorderLayout(0, 8));
		footer.setOpaque(false);
		JLabel apiLabel = new JLabel("SERVIÇO REST");
		apiLabel.setForeground(MUTED);
		apiLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
		connectionStatus.setForeground(NAVY);
		connectionStatus.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		footer.add(apiLabel, BorderLayout.NORTH);
		footer.add(connectionStatus, BorderLayout.CENTER);

		sidebar.add(brand, BorderLayout.NORTH);
		sidebar.add(sideContent, BorderLayout.CENTER);
		sidebar.add(footer, BorderLayout.SOUTH);
		return sidebar;
	}

	private JButton navButton(String text, String page, boolean selected) {
		JButton button = new JButton(text);
		button.setHorizontalAlignment(SwingConstants.LEFT);
		styleNavigationButton(button, selected);
		navigationButtons.add(button);
		button.addActionListener(event -> {
			pageLayout.show(pages, page);
			currentPage = page;
			if (page.equals("history")) {
				carregarHistorico();
			} else if (page.equals("workers")) {
				carregarTrabalhadores();
			}
			for (JButton navigationButton : navigationButtons) {
				styleNavigationButton(navigationButton, navigationButton == button);
			}
		});
		return button;
	}

	private void styleNavigationButton(JButton button, boolean selected) {
		button.setForeground(NAVY);
		button.setFont(new Font(Font.SANS_SERIF, selected ? Font.BOLD : Font.PLAIN, 13));
		button.setFocusPainted(false);
		button.setOpaque(false);
		button.setContentAreaFilled(false);
		button.setBorderPainted(true);
		button.setBorder(selected
				? BorderFactory.createCompoundBorder(
						BorderFactory.createMatteBorder(0, 3, 0, 0, BLUE),
						BorderFactory.createEmptyBorder(12, 9, 12, 8))
				: BorderFactory.createEmptyBorder(12, 12, 12, 8));
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
	}

	private JPanel buildMainContent() {
		JPanel content = new JPanel(new BorderLayout(0, 20));
		content.setBackground(CANVAS);
		content.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
		content.add(buildHeader(), BorderLayout.NORTH);

		pages.setOpaque(false);
		pages.add(buildOverviewPage(), "overview");
		pages.add(buildMachinesPage(), "machines");
		pages.add(buildAlertsPage(), "alerts");
		pages.add(buildHistoryPage(), "history");
		pages.add(buildSimulationPage(), "simulation");
		pages.add(buildImportPage(), "import");
		pages.add(buildConfigPage(), "config");
		if (api.isAdmin()) {
			pages.add(buildWorkersPage(), "workers");
		}
		content.add(pages, BorderLayout.CENTER);
		return content;
	}

	private JPanel buildHeader() {
		JPanel header = new JPanel(new BorderLayout(16, 8));
		header.setOpaque(false);
		JPanel heading = new JPanel(new GridLayout(2, 1, 0, 5));
		heading.setOpaque(false);
		JLabel title = new JLabel("Painel de produção");
		title.setForeground(NAVY);
		title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 25));
		lastUpdated.setForeground(MUTED);
		lastUpdated.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		heading.add(title);
		heading.add(lastUpdated);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
		actions.setOpaque(false);
		styleButton(refreshButton, false);
		styleButton(logoutButton, false);
		styleButton(addReadingButton, true);
		styleButton(addMachineButton, true);
		actions.add(refreshButton);
		actions.add(addReadingButton);
		actions.add(addMachineButton);
		actions.add(logoutButton);

		header.add(heading, BorderLayout.CENTER);
		header.add(actions, BorderLayout.EAST);
		return header;
	}

	private JPanel buildOverviewPage() {
		JPanel page = new JPanel(new BorderLayout(0, 18));
		page.setOpaque(false);
		JPanel stats = new JPanel(new GridLayout(1, 4, 14, 0));
		stats.setOpaque(false);
		stats.add(statCard("MÁQUINAS CADASTRADAS", machineCount, new Color(37, 99, 235)));
		stats.add(statCard("PRODUÇÃO NORMAL", normalCount, new Color(16, 148, 103)));
		stats.add(statCard("EM ATENÇÃO", attentionCount, new Color(217, 119, 6)));
		stats.add(statCard("ALERTAS ATIVOS", activeAlertCount, new Color(220, 65, 75)));

		JPanel monitorCard = cardPanel();
		monitorCard.setLayout(new BorderLayout(0, 12));
		JPanel cardHeader = new JPanel(new BorderLayout());
		cardHeader.setOpaque(false);
		cardHeader.add(sectionTitle("Indicadores de produção"), BorderLayout.WEST);
		styleButton(exportIndicatorsButton, false);
		styleButton(clearOverviewPanelButton, false);
		exportIndicatorsButton.setEnabled(false);
		JPanel cardActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		cardActions.setOpaque(false);
		adicionarSeletorPeriodo(cardActions, overviewPeriodSelector);
		cardActions.add(exportIndicatorsButton);
		cardActions.add(clearOverviewPanelButton);
		cardHeader.add(cardActions, BorderLayout.EAST);
		monitorCard.add(cardHeader, BorderLayout.NORTH);

		JPanel chartCard = cardPanel();
		chartCard.setLayout(new BorderLayout(0, 8));
		chartCard.add(overviewChartTitle, BorderLayout.NORTH);
		JScrollPane chartScroll = new JScrollPane(
				graficoIndicadores,
				JScrollPane.VERTICAL_SCROLLBAR_NEVER,
				JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		chartScroll.setBorder(BorderFactory.createLineBorder(BORDER));
		chartScroll.getViewport().setBackground(Color.WHITE);
		chartCard.add(chartScroll, BorderLayout.CENTER);

		JSplitPane overviewSplit = new JSplitPane(
				JSplitPane.VERTICAL_SPLIT, chartCard, tableScroll(overviewTable));
		overviewSplit.setResizeWeight(0.48);
		overviewSplit.setDividerLocation(240);
		overviewSplit.setContinuousLayout(true);
		overviewSplit.setBorder(null);
		overviewSplit.setOpaque(false);
		monitorCard.add(overviewSplit, BorderLayout.CENTER);
		page.add(stats, BorderLayout.NORTH);
		page.add(monitorCard, BorderLayout.CENTER);
		return page;
	}

	private JPanel buildImportPage() {
		JPanel page = cardPanel();
		page.setLayout(new BorderLayout(0, 14));
		page.add(sectionTitle("Importação de leituras CSV"), BorderLayout.NORTH);

		JLabel orientacao = new JLabel("<html>Selecione um arquivo CSV com as colunas "
				+ "<b>maquina_id, inicio_intervalo, fim_intervalo, quantidade, unidade</b>. "
				+ "<b>chave_evento</b> é opcional.</html>");
		orientacao.setForeground(MUTED);
		orientacao.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));

		JPanel topo = new JPanel(new BorderLayout(12, 0));
		topo.setOpaque(false);
		topo.add(orientacao, BorderLayout.CENTER);
		styleButton(importCsvButton, true);
		styleButton(clearImportPanelButton, false);
		JPanel acoesImportacao = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		acoesImportacao.setOpaque(false);
		acoesImportacao.add(importCsvButton);
		acoesImportacao.add(clearImportPanelButton);
		topo.add(acoesImportacao, BorderLayout.EAST);

		JTable rejeitadas = createTable(rejectedImportModel, -1);
		rejeitadas.getColumnModel().getColumn(1).setPreferredWidth(360);
		rejeitadas.getColumnModel().getColumn(2).setPreferredWidth(420);

		JPanel conteudo = new JPanel(new BorderLayout(0, 12));
		conteudo.setOpaque(false);
		conteudo.add(topo, BorderLayout.NORTH);
		conteudo.add(tableScroll(rejeitadas), BorderLayout.CENTER);
		JLabel legenda = new JLabel("Linhas válidas são enviadas à API; linhas rejeitadas são listadas acima.");
		legenda.setForeground(MUTED);
		page.add(conteudo, BorderLayout.CENTER);
		page.add(legenda, BorderLayout.SOUTH);
		return page;
	}

	private JPanel buildConfigPage() {
		JPanel page = cardPanel();
		page.setLayout(new BorderLayout(0, 14));
		page.add(sectionTitle("Configurações persistidas"), BorderLayout.NORTH);

		JPanel informacoes = new JPanel(new GridLayout(0, 1, 0, 10));
		informacoes.setOpaque(false);
		JLabel arquivo = new JLabel("Arquivo binário: monitor-config.dat");
		JLabel janela = new JLabel("Janela de indicadores (segundos)");
		JLabel ausencia = new JLabel("Limite de ausência sem novas leituras (segundos)");
		JLabel maquinas = new JLabel(
				"Persistidas por máquina: nome, unidade, limite mínimo, superprodução e intervalo.");
		for (JLabel item : new JLabel[] { arquivo, janela, ausencia, maquinas }) {
			item.setForeground(NAVY);
			item.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
			informacoes.add(item);
		}

		JPanel janelaControle = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		janelaControle.setOpaque(false);
		windowField.setPreferredSize(new Dimension(100, 32));
		absenceField.setPreferredSize(new Dimension(100, 32));
		styleButton(applyWindowButton, true);
		janelaControle.add(new JLabel("Nova janela:"));
		janelaControle.add(windowField);
		janelaControle.add(new JLabel("segundos"));
		janelaControle.add(new JLabel("Limite de ausência:"));
		janelaControle.add(absenceField);
		janelaControle.add(new JLabel("segundos"));
		janelaControle.add(applyWindowButton);

		JPanel acoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		acoes.setOpaque(false);
		styleButton(saveConfigButton, true);
		styleButton(loadConfigButton, false);
		acoes.add(saveConfigButton);
		acoes.add(loadConfigButton);

		JPanel versoes = new JPanel(new BorderLayout(8, 8));
		versoes.setOpaque(false);
		JLabel versoesLabel = new JLabel("Versões anteriores (criadas antes de alterações importantes)");
		versoesLabel.setForeground(NAVY);
		versionSelector.setRenderer((list, value, index, selected, focused) ->
				new JLabel(value == null ? "" : "#" + value.id() + " · "
						+ value.criadoEm() + " · " + value.descricao()));
		JPanel acoesVersao = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		acoesVersao.setOpaque(false);
		styleButton(restoreVersionButton, true);
		restoreVersionButton.setEnabled(false);
		versionSelector.addActionListener(event ->
				restoreVersionButton.setEnabled(versionSelector.getSelectedItem() != null));
		acoesVersao.add(versionSelector);
		acoesVersao.add(restoreVersionButton);
		versoes.add(versoesLabel, BorderLayout.NORTH);
		versoes.add(acoesVersao, BorderLayout.CENTER);

		JPanel conteudo = new JPanel(new BorderLayout(0, 16));
		conteudo.setOpaque(false);
		conteudo.add(informacoes, BorderLayout.NORTH);
		JPanel controles = new JPanel(new GridLayout(0, 1, 0, 16));
		controles.setOpaque(false);
		controles.add(janelaControle);
		controles.add(acoes);
		controles.add(versoes);
		conteudo.add(controles, BorderLayout.CENTER);
		page.add(conteudo, BorderLayout.CENTER);
		return page;
	}

	private JPanel buildSimulationPage() {
		JPanel page = cardPanel();
		page.setLayout(new BorderLayout(0, 18));
		page.add(sectionTitle("Simulador de máquinas"), BorderLayout.NORTH);

		JPanel scenarios = new JPanel(new GridLayout(1, 4, 12, 0));
		scenarios.setOpaque(false);
		scenarios.add(scenarioCard("Produção normal",
				CenarioSimulacao.PRODUCAO_NORMAL.descricao()));
		scenarios.add(scenarioCard("Baixa produção",
				CenarioSimulacao.BAIXA_PRODUCAO.descricao()));
		scenarios.add(scenarioCard("Superprodução",
				CenarioSimulacao.SUPERPRODUCAO.descricao()));
		scenarios.add(scenarioCard("Ausência de envio",
				CenarioSimulacao.AUSENCIA_ENVIO.descricao()));

		JPanel controls = new JPanel(new GridLayout(0, 1, 0, 8));
		controls.setOpaque(false);
		styleButton(simulationButton, true);
		styleButton(generateDatasetButton, false);
		simulationStatus.setForeground(NAVY);
		datasetStatus.setForeground(MUTED);
		controls.add(simulationButton);
		controls.add(simulationStatus);
		controls.add(generateDatasetButton);
		controls.add(datasetStatus);

		JPanel content = new JPanel(new BorderLayout(0, 20));
		content.setOpaque(false);
		content.add(scenarios, BorderLayout.NORTH);
		content.add(controls, BorderLayout.CENTER);
		page.add(content, BorderLayout.CENTER);
		return page;
	}

	private JPanel scenarioCard(String title, String description) {
		JPanel card = cardPanel();
		card.setLayout(new BorderLayout(0, 10));
		card.add(sectionTitle(title), BorderLayout.NORTH);
		JLabel detail = new JLabel("<html>" + description + "</html>");
		detail.setForeground(MUTED);
		detail.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		card.add(detail, BorderLayout.CENTER);
		return card;
	}

	private JPanel buildMachinesPage() {
		JPanel page = cardPanel();
		page.setLayout(new BorderLayout(0, 14));
		JPanel cardHeader = new JPanel(new BorderLayout());
		cardHeader.setOpaque(false);
		cardHeader.add(sectionTitle("Máquinas monitoradas"), BorderLayout.WEST);
		JLabel hint = new JLabel("Produção e situação no período selecionado");
		hint.setForeground(MUTED);
		hint.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
		JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		headerActions.setOpaque(false);
		adicionarSeletorPeriodo(headerActions, machinesPeriodSelector);
		styleButton(clearMachinesPanelButton, false);
		headerActions.add(hint);
		headerActions.add(clearMachinesPanelButton);
		cardHeader.add(headerActions, BorderLayout.EAST);
		page.add(cardHeader, BorderLayout.NORTH);
		page.add(tableScroll(machineTable), BorderLayout.CENTER);
		styleButton(editMachineButton, false);
		editMachineButton.setEnabled(false);
		deleteMachineButton.setEnabled(false);
		JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		actions.setOpaque(false);
		styleButton(deleteMachineButton, false);
		actions.add(editMachineButton);
		actions.add(deleteMachineButton);
		page.add(actions, BorderLayout.SOUTH);
		return page;
	}

	private JPanel buildAlertsPage() {
		JPanel page = cardPanel();
		page.setLayout(new BorderLayout(0, 14));
		JPanel cardHeader = new JPanel(new BorderLayout());
		cardHeader.setOpaque(false);
		cardHeader.add(sectionTitle("Central de alertas"), BorderLayout.WEST);
		alertPeriodHint.setForeground(MUTED);
		alertPeriodHint.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
		styleButton(clearAlertsPanelButton, false);
		JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		headerActions.setOpaque(false);
		adicionarSeletorPeriodo(headerActions, alertsPeriodSelector);
		headerActions.add(alertPeriodHint);
		headerActions.add(clearAlertsPanelButton);
		cardHeader.add(headerActions, BorderLayout.EAST);
		page.add(cardHeader, BorderLayout.NORTH);
		page.add(tableScroll(alertTable), BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		actions.setOpaque(false);
		styleButton(acknowledgeButton, false);
		styleButton(resolveButton, true);
		styleButton(maintenanceButton, false);
		acknowledgeButton.setEnabled(false);
		resolveButton.setEnabled(false);
		maintenanceButton.setEnabled(false);
		actions.add(acknowledgeButton);
		actions.add(maintenanceButton);
		actions.add(resolveButton);
		page.add(actions, BorderLayout.SOUTH);
		return page;
	}

	private JPanel buildWorkersPage() {
		JPanel page = cardPanel();
		page.setLayout(new BorderLayout(0, 14));
		JPanel header = new JPanel(new BorderLayout());
		header.setOpaque(false);
		header.add(sectionTitle("Gestão de trabalhadores"), BorderLayout.WEST);
		styleButton(addWorkerButton, true);
		header.add(addWorkerButton, BorderLayout.EAST);
		page.add(header, BorderLayout.NORTH);
		page.add(tableScroll(workerTable), BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		actions.setOpaque(false);
		styleButton(editWorkerButton, false);
		styleButton(toggleWorkerButton, false);
		editWorkerButton.setEnabled(false);
		toggleWorkerButton.setEnabled(false);
		actions.add(editWorkerButton);
		actions.add(toggleWorkerButton);
		page.add(actions, BorderLayout.SOUTH);
		workerTable.getSelectionModel().addListSelectionListener(event -> {
			if (!event.getValueIsAdjusting()) {
				atualizarAcoesTrabalhador();
			}
		});
		return page;
	}

	private JPanel buildHistoryPage() {
		JPanel page = cardPanel();
		page.setLayout(new BorderLayout(0, 14));
		JPanel cardHeader = new JPanel(new BorderLayout(0, 8));
		cardHeader.setOpaque(false);
		JPanel titleAndPeriod = new JPanel(new BorderLayout());
		titleAndPeriod.setOpaque(false);
		titleAndPeriod.add(sectionTitle("Histórico de leituras"), BorderLayout.WEST);
		JPanel periodControl = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		periodControl.setOpaque(false);
		adicionarSeletorPeriodo(periodControl, historyPeriodSelector);
		titleAndPeriod.add(periodControl, BorderLayout.EAST);
		cardHeader.add(titleAndPeriod, BorderLayout.NORTH);
		JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		filters.setOpaque(false);
		historyMachine.setPreferredSize(new Dimension(220, 32));
		historyMachine.setRenderer((list, value, index, selected, focused) ->
				new JLabel(value == null ? "" : value.nome() + "  ·  " + value.unidade()));
		styleButton(historyRefreshButton, true);
		styleButton(exportReadingsButton, false);
		styleButton(clearHistoryPanelButton, false);
		exportReadingsButton.setEnabled(false);
		historyRefreshButton.addActionListener(event -> carregarHistorico());
		filters.add(historyMachine);
		filters.add(historyRefreshButton);
		filters.add(exportReadingsButton);
		filters.add(clearHistoryPanelButton);
		cardHeader.add(filters, BorderLayout.SOUTH);
		page.add(cardHeader, BorderLayout.NORTH);
		JPanel chartCard = cardPanel();
		chartCard.setLayout(new BorderLayout(0, 8));
		chartCard.add(historyChartTitle, BorderLayout.NORTH);
		JScrollPane chartScroll = new JScrollPane(
				graficoHistorico,
				JScrollPane.VERTICAL_SCROLLBAR_NEVER,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		chartScroll.setBorder(BorderFactory.createLineBorder(BORDER));
		chartScroll.getViewport().setBackground(Color.WHITE);
		chartCard.add(chartScroll, BorderLayout.CENTER);

		JSplitPane historySplit = new JSplitPane(
				JSplitPane.VERTICAL_SPLIT, chartCard, tableScroll(historyTable));
		historySplit.setResizeWeight(0.43);
		historySplit.setDividerLocation(230);
		historySplit.setContinuousLayout(true);
		historySplit.setBorder(null);
		historySplit.setOpaque(false);
		page.add(historySplit, BorderLayout.CENTER);
		styleButton(editReadingButton, false);
		editReadingButton.setEnabled(false);
		deleteReadingButton.setEnabled(false);
		JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		actions.setOpaque(false);
		styleButton(deleteReadingButton, false);
		actions.add(editReadingButton);
		actions.add(deleteReadingButton);
		page.add(actions, BorderLayout.SOUTH);
		return page;
	}

	private JPanel statCard(String title, JLabel value, Color accent) {
		JPanel card = cardPanel();
		card.setLayout(new BorderLayout(0, 12));
		JLabel label = new JLabel(title);
		label.setForeground(MUTED);
		label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
		value.setForeground(accent);
		value.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
		card.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 3, 0, 0, accent),
				BorderFactory.createEmptyBorder(16, 17, 16, 16)));
		card.add(label, BorderLayout.NORTH);
		card.add(value, BorderLayout.CENTER);
		return card;
	}

	private JPanel cardPanel() {
		JPanel panel = new JPanel();
		panel.setBackground(Color.WHITE);
		panel.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(BORDER),
				BorderFactory.createEmptyBorder(16, 16, 16, 16)));
		return panel;
	}

	private JLabel sectionTitle(String text) {
		JLabel label = new JLabel(text);
		label.setForeground(NAVY);
		label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
		return label;
	}

	private JScrollPane tableScroll(JTable table) {
		JScrollPane scroll = new JScrollPane(table);
		scroll.setBorder(BorderFactory.createLineBorder(BORDER));
		scroll.getViewport().setBackground(Color.WHITE);
		return scroll;
	}

	private JTable createTable(DefaultTableModel model, int statusColumn) {
		JTable table = new JTable(model);
		table.setRowHeight(38);
		table.setShowVerticalLines(false);
		table.setGridColor(new Color(237, 241, 246));
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setFillsViewportHeight(true);
		table.setAutoCreateRowSorter(true);
		table.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		table.getTableHeader().setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
		table.getTableHeader().setForeground(MUTED);
		table.getTableHeader().setBackground(new Color(248, 250, 252));
		table.getTableHeader().setPreferredSize(new Dimension(0, 38));
		table.setDefaultRenderer(Object.class, new StatusRenderer(statusColumn));
		table.setDefaultRenderer(BigDecimal.class, new DefaultTableCellRenderer() {
			@Override
			public Component getTableCellRendererComponent(
					JTable target, Object value, boolean selected, boolean focused, int row, int column) {
				super.getTableCellRendererComponent(target, value, selected, focused, row, column);
				setText(value instanceof BigDecimal decimal ? NUMBER_FORMAT.format(decimal) : "");
				setHorizontalAlignment(SwingConstants.RIGHT);
				setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 9));
				return this;
			}
		});
		table.setDefaultRenderer(LocalDateTime.class, new DefaultTableCellRenderer() {
			@Override
			public Component getTableCellRendererComponent(
					JTable target, Object value, boolean selected, boolean focused, int row, int column) {
				super.getTableCellRendererComponent(target, value, selected, focused, row, column);
				setText(value instanceof LocalDateTime dateTime ? dateTime.format(DATE_FORMAT) : "");
				setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 9));
				return this;
			}
		});
		return table;
	}

	private DefaultTableModel tableModel(String... columns) {
		return new DefaultTableModel(columns, 0) {
			@Override
			public Class<?> getColumnClass(int columnIndex) {
				for (int row = 0; row < getRowCount(); row++) {
					Object value = getValueAt(row, columnIndex);
					if (value != null) {
						return value.getClass();
					}
				}
				return Object.class;
			}

			@Override
			public boolean isCellEditable(int row, int column) {
				return false;
			}
		};
	}

	private void styleButton(JButton button, boolean primary) {
		button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, primary ? 13 : 12));
		button.setOpaque(false);
		button.setContentAreaFilled(false);
		button.setFocusPainted(false);
		button.setBorderPainted(false);
		button.setForeground(NAVY);
		button.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
		button.setMargin(new Insets(4, 6, 4, 6));
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
	}

	private void configurarSeletorPeriodo(
			JComboBox<PeriodoExibicao> selector, Consumer<PeriodoExibicao> onChange) {
		selector.addActionListener(event -> {
			if (selector.getSelectedItem() instanceof PeriodoExibicao periodo) {
				onChange.accept(periodo);
			}
		});
	}

	private void adicionarSeletorPeriodo(JPanel parent, JComboBox<PeriodoExibicao> selector) {
		JLabel label = new JLabel("Período:");
		label.setForeground(MUTED);
		label.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		selector.setPreferredSize(new Dimension(150, 32));
		parent.add(label);
		parent.add(selector);
	}

	private void pararAtualizacoes() {
		refreshTimer.stop();
		fecharPopupAlerta();
		simulador.close();
		for (SwingWorker<?, ?> worker : List.copyOf(activeWorkers)) {
			worker.cancel(true);
		}
		activeWorkers.clear();
	}

	private void encerrarSessao() {
		pararAtualizacoes();
		api.encerrarSessao();
		dispose();
		logoutAction.run();
	}

	private void atualizarPainel() {
		if (refreshInProgress) {
			return;
		}
		refreshInProgress = true;
		PeriodoExibicao requestedOverviewPeriodo = overviewPeriodo;
		PeriodoExibicao requestedMachinesPeriodo = machinesPeriodo;
		PeriodoExibicao requestedAlertsPeriodo = alertsPeriodo;
		runAsync(() -> {
			List<MaquinaResponseDTO> loadedMachines = api.listarMaquinas();
			List<IndicadorProducaoResponseDTO> loadedOverviewIndicators = new ArrayList<>();
			List<IndicadorProducaoResponseDTO> loadedMachineIndicators = new ArrayList<>();
			for (MaquinaResponseDTO machine : loadedMachines) {
				IndicadorProducaoResponseDTO overviewIndicator =
						api.buscarIndicadores(machine.id(), requestedOverviewPeriodo.segundos());
				loadedOverviewIndicators.add(overviewIndicator);
				loadedMachineIndicators.add(requestedMachinesPeriodo == requestedOverviewPeriodo
						? overviewIndicator
						: api.buscarIndicadores(machine.id(), requestedMachinesPeriodo.segundos()));
			}
			return new Snapshot(
					loadedMachines,
					loadedOverviewIndicators,
					loadedMachineIndicators,
					api.listarAlertas(),
					api.buscarConfiguracoes(),
					api.listarVersoes(),
					requestedOverviewPeriodo,
					requestedMachinesPeriodo,
					requestedAlertsPeriodo);
		}, snapshot -> {
			refreshInProgress = false;
			if (snapshot.overviewPeriodo() != overviewPeriodo
					|| snapshot.machinesPeriodo() != machinesPeriodo
					|| snapshot.alertsPeriodo() != alertsPeriodo) {
				atualizarPainel();
				return;
			}
			machines = snapshot.machines();
			overviewIndicators = snapshot.overviewIndicators();
			machineIndicators = snapshot.machineIndicators();
			notificarAlertasNovos(snapshot.alerts());
			LocalDateTime inicioPeriodo = HorarioAplicacao.agora().minusSeconds(alertsPeriodo.segundos());
			alerts = snapshot.alerts().stream()
					.filter(alert -> alert.estado() != EstadoAlerta.RESOLVIDO
							|| !alert.criadoEm().isBefore(inicioPeriodo))
					.toList();
			windowField.setText(Integer.toString(snapshot.configuracoes().janelaIndicadoresSegundos()));
			absenceField.setText(Integer.toString(snapshot.configuracoes().limiteAusenciaSegundos()));
			atualizarTextosPeriodos();
			popularVersoes(snapshot.versoes());
			graficoIndicadores.setDados(machines, overviewIndicators);
			exportIndicatorsButton.setEnabled(
					!machines.isEmpty() && machines.size() == overviewIndicators.size());
			popularTabelas();
			atualizarResumo();
			connectionErrorShown = false;
			connectionStatus.setText("●  API conectada");
			connectionStatus.setForeground(new Color(12, 132, 91));
			lastUpdated.setText("Última atualização: " + HorarioAplicacao.agora().format(DATE_FORMAT));
		}, exception -> {
			refreshInProgress = false;
			if (requestedOverviewPeriodo != overviewPeriodo
					|| requestedMachinesPeriodo != machinesPeriodo
					|| requestedAlertsPeriodo != alertsPeriodo) {
				atualizarPainel();
				return;
			}
			connectionStatus.setText("●  API indisponível");
			connectionStatus.setForeground(new Color(183, 57, 68));
			if (!connectionErrorShown) {
				connectionErrorShown = true;
				exibirErro("Não foi possível atualizar o painel.", exception);
			}
		});
	}

	private void limparPainel(String painel) {
		switch (painel) {
			case "overview" -> {
				overviewModel.setRowCount(0);
				graficoIndicadores.setDados(List.of(), List.of());
				machineCount.setText("—");
				normalCount.setText("—");
				attentionCount.setText("—");
				activeAlertCount.setText("—");
				exportIndicatorsButton.setEnabled(false);
			}
			case "machines" -> {
				machineModel.setRowCount(0);
				machineTable.clearSelection();
			}
			case "alerts" -> {
				alertModel.setRowCount(0);
				alertTable.clearSelection();
			}
			case "history" -> {
				historyModel.setRowCount(0);
				graficoHistorico.setLeituras(List.of());
				historyTable.clearSelection();
				exportReadingsButton.setEnabled(false);
			}
			case "import" -> rejectedImportModel.setRowCount(0);
			default -> throw new IllegalArgumentException("Painel desconhecido: " + painel);
		}
		atualizarBotaoEditarMaquina();
		atualizarBotaoEditarLeitura();
		atualizarBotoesAlerta();
	}

	private void popularVersoes(List<VersaoSistemaResponseDTO> versoes) {
		Long versaoSelecionada = versionSelector.getSelectedItem() instanceof VersaoSistemaResponseDTO selecionada
				? selecionada.id() : null;
		versionSelector.removeAllItems();
		for (VersaoSistemaResponseDTO versao : versoes) {
			versionSelector.addItem(versao);
			if (versao.id().equals(versaoSelecionada)) {
				versionSelector.setSelectedItem(versao);
			}
		}
		restoreVersionButton.setEnabled(versionSelector.getSelectedItem() != null);
	}

	private void restaurarVersaoSelecionada() {
		if (!(versionSelector.getSelectedItem() instanceof VersaoSistemaResponseDTO versao)) {
			return;
		}
		if (JOptionPane.showConfirmDialog(this,
				"Restaurar a versão #" + versao.id() + "?",
				"Restaurar versão",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		restoreVersionButton.setEnabled(false);
		runAsync(() -> {
			api.restaurarVersao(versao.id(), api.codigoTrabalhadorAtual());
			return null;
		}, ignored -> {
			JOptionPane.showMessageDialog(this,
					"Versão #" + versao.id() + " restaurada. O estado anterior também foi salvo como versão.",
					"Restauração concluída", JOptionPane.INFORMATION_MESSAGE);
			atualizarPainel();
			carregarJanelaIndicadores();
		}, exception -> {
			restoreVersionButton.setEnabled(true);
			exibirErro("Não foi possível restaurar a versão.", exception);
		});
	}

	private void atualizarTextosJanela(int segundos) {
		windowField.setText(Integer.toString(segundos));
	}

	private void atualizarTextosPeriodos() {
		overviewChartTitle.setText("Produção x limite mínimo — " + overviewPeriodo.rotuloCompleto());
		overviewModel.setColumnIdentifiers(new Object[] {
				"Máquina", "Produção / " + overviewPeriodo.rotuloCurto(), "Limite", "Unidade", "Situação"
		});
		alertPeriodHint.setText("Alertas ativos sempre visíveis; resolvidos filtrados: "
				+ alertsPeriodo.rotuloCompleto());
		atualizarTituloGraficoHistorico();
	}

	private void notificarAlertasNovos(List<AlertaResponseDTO> alertasRecebidos) {
		List<AlertaResponseDTO> novos;
		if (!alertSnapshotLoaded) {
			alertasRecebidos.stream().map(AlertaResponseDTO::id).forEach(knownAlertIds::add);
			alertSnapshotLoaded = true;
			novos = alertasRecebidos.stream()
					.filter(alerta -> alerta.criadoEm() != null && alerta.criadoEm().isAfter(iniciouEm))
					.toList();
		} else {
			novos = alertasRecebidos.stream()
					.filter(alerta -> knownAlertIds.add(alerta.id()))
					.toList();
		}
		if (novos.isEmpty()) {
			return;
		}
		String mensagem = novos.stream()
				.map(alerta -> {
					String maquina = machines.stream()
							.filter(item -> item.id().equals(alerta.maquinaId()))
							.map(MaquinaResponseDTO::nome)
							.findFirst()
							.orElse("Máquina " + alerta.maquinaId());
					return maquina + ": " + ruleLabel(alerta.tipoRegra());
				})
				.collect(java.util.stream.Collectors.joining("\n"));
		mostrarPopupAlerta(
				novos.size() == 1 ? "NOVO ALERTA" : "NOVOS ALERTAS",
				mensagem);
	}

	private void mostrarPopupAlerta(String titulo, String mensagem) {
		fecharPopupAlerta();

		Color destaque = new Color(217, 119, 6);
		JLabel indicador = new JLabel("●");
		indicador.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
		indicador.setForeground(new Color(220, 65, 75));

		JLabel tituloLabel = new JLabel(titulo);
		tituloLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
		tituloLabel.setForeground(NAVY);
		JLabel subtituloLabel = new JLabel("Monitor de produção");
		subtituloLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
		subtituloLabel.setForeground(MUTED);

		JPanel cabecalhoTexto = new JPanel(new BorderLayout(0, 3));
		cabecalhoTexto.setOpaque(false);
		cabecalhoTexto.add(tituloLabel, BorderLayout.NORTH);
		cabecalhoTexto.add(subtituloLabel, BorderLayout.SOUTH);

		JButton fecharButton = new JButton("×");
		fecharButton.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
		fecharButton.setForeground(MUTED);
		fecharButton.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
		fecharButton.setContentAreaFilled(false);
		fecharButton.setFocusPainted(false);
		fecharButton.setBorderPainted(false);
		fecharButton.addActionListener(event -> fecharPopupAlerta());

		JPanel cabecalho = new JPanel(new BorderLayout(10, 0));
		cabecalho.setOpaque(false);
		cabecalho.add(indicador, BorderLayout.WEST);
		cabecalho.add(cabecalhoTexto, BorderLayout.CENTER);
		cabecalho.add(fecharButton, BorderLayout.EAST);

		String mensagemLimitada = mensagem;
		String[] linhas = mensagem.split("\\R");
		if (linhas.length > 4) {
			mensagemLimitada = String.join("\n", java.util.Arrays.copyOf(linhas, 4))
					+ "\n+" + (linhas.length - 4) + " outros alertas";
		}
		JTextArea corpo = new JTextArea(mensagemLimitada);
		corpo.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		corpo.setForeground(new Color(65, 79, 99));
		corpo.setOpaque(false);
		corpo.setEditable(false);
		corpo.setFocusable(false);
		corpo.setLineWrap(true);
		corpo.setWrapStyleWord(true);
		corpo.setRows(Math.min(4, Math.max(1, linhas.length)));
		corpo.setColumns(34);
		corpo.setBorder(BorderFactory.createEmptyBorder(10, 26, 0, 4));

		JPanel conteudo = new JPanel(new BorderLayout(0, 0));
		conteudo.setOpaque(false);
		conteudo.add(cabecalho, BorderLayout.NORTH);
		conteudo.add(corpo, BorderLayout.CENTER);

		JPanel cartao = new JPanel(new BorderLayout(0, 0));
		cartao.setBackground(Color.WHITE);
		cartao.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(new Color(238, 190, 125)),
				BorderFactory.createEmptyBorder(13, 14, 13, 14)));
		JPanel faixa = new JPanel();
		faixa.setBackground(destaque);
		faixa.setPreferredSize(new Dimension(5, 1));
		cartao.add(faixa, BorderLayout.WEST);
		cartao.add(conteudo, BorderLayout.CENTER);

		alertPopup = new JWindow(this);
		alertPopup.setFocusableWindowState(false);
		alertPopup.setContentPane(cartao);
		alertPopup.pack();

		GraphicsConfiguration configuracao = getGraphicsConfiguration();
		Rectangle limites = configuracao.getBounds();
		Insets recuos = Toolkit.getDefaultToolkit().getScreenInsets(configuracao);
		int margem = 18;
		int x = limites.x + limites.width - recuos.right - alertPopup.getWidth() - margem;
		int y = limites.y + limites.height - recuos.bottom - alertPopup.getHeight() - margem;
		alertPopup.setLocation(Math.max(limites.x + recuos.left + margem, x),
				Math.max(limites.y + recuos.top + margem, y));
		alertPopup.setVisible(true);

		alertBlinkTimer = new Timer(450, event -> indicador.setForeground(
				indicador.getForeground().equals(new Color(220, 65, 75))
						? new Color(248, 177, 82) : new Color(220, 65, 75)));
		alertBlinkTimer.start();
		alertDismissTimer = new Timer(8500, event -> fecharPopupAlerta());
		alertDismissTimer.setRepeats(false);
		alertDismissTimer.start();
	}

	private void fecharPopupAlerta() {
		if (alertBlinkTimer != null) {
			alertBlinkTimer.stop();
			alertBlinkTimer = null;
		}
		if (alertDismissTimer != null) {
			alertDismissTimer.stop();
			alertDismissTimer = null;
		}
		if (alertPopup != null) {
			alertPopup.setVisible(false);
			alertPopup.dispose();
			alertPopup = null;
		}
	}

	private void popularTabelas() {
		Long selectedMachineId = historyMachine.getSelectedItem() instanceof MaquinaResponseDTO selected
				? selected.id() : null;
		atualizandoOpcoesDeMaquinas = true;
		try {
			historyMachine.removeAllItems();
			for (MaquinaResponseDTO machine : machines) {
				historyMachine.addItem(machine);
				if (machine.id().equals(selectedMachineId)) {
					historyMachine.setSelectedItem(machine);
				}
			}
		} finally {
			atualizandoOpcoesDeMaquinas = false;
		}
		Long maquinaSelecionada = historyMachine.getSelectedItem() instanceof MaquinaResponseDTO selected
				? selected.id() : null;
		if (!Objects.equals(selectedMachineId, maquinaSelecionada)) {
			graficoHistorico.setLeituras(List.of());
			historyModel.setRowCount(0);
			atualizarTituloGraficoHistorico();
		}
		atualizarBotaoExportarLeituras();

		overviewModel.setRowCount(0);
		for (int index = 0; index < machines.size(); index++) {
			MaquinaResponseDTO machine = machines.get(index);
			IndicadorProducaoResponseDTO indicator = overviewIndicators.get(index);
			String status = statusLabel(indicator.status());
			overviewModel.addRow(new Object[] {
					machine.nome(),
					indicator.quantidadeProduzida(),
					indicator.limiteMinimo(),
					indicator.unidade(),
					status
			});
		}

		machineModel.setRowCount(0);
		for (int index = 0; index < machines.size(); index++) {
			MaquinaResponseDTO machine = machines.get(index);
			IndicadorProducaoResponseDTO indicator = machineIndicators.get(index);
			machineModel.addRow(new Object[] {
					machine.id(),
					machine.nome(),
					machine.unidade(),
					machine.limiteMin(),
					machine.intervaloSeg(),
					machine.limiteSuperproducao(),
					machine.manutencaoProgramadaEm(),
					machine.antecedenciaManutencaoDias(),
					machine.codigoResponsavelEdicao(),
					statusLabel(indicator.status())
			});
		}

		alertModel.setRowCount(0);
		for (AlertaResponseDTO alert : alerts) {
			MaquinaResponseDTO machine = machines.stream()
					.filter(item -> item.id().equals(alert.maquinaId()))
					.findFirst()
					.orElse(null);
			alertModel.addRow(new Object[] {
					alert.id(),
					machine == null ? "Máquina " + alert.maquinaId() : machine.nome(),
					ruleLabel(alert.tipoRegra()),
					alertLabel(alert.estado()),
					alert.criadoEm(),
					alert.codigoResponsavel() == null ? "" : alert.codigoResponsavel() + " — " + alert.nomeResponsavel(),
					alert.observacoes()
			});
		}
		atualizarBotoesAlerta();
		atualizarBotaoEditarMaquina();
	}

	private void carregarHistorico() {
		if (!(historyMachine.getSelectedItem() instanceof MaquinaResponseDTO selectedMachine)) {
			return;
		}
		PeriodoExibicao requestedPeriodo = historyPeriodo;
		runAsync(() -> api.listarLeituras(selectedMachine.id(), requestedPeriodo.segundos()), readings -> {
			if (!(historyMachine.getSelectedItem() instanceof MaquinaResponseDTO currentMachine)
					|| !currentMachine.id().equals(selectedMachine.id())
					|| requestedPeriodo != historyPeriodo) {
				return;
			}
			graficoHistorico.setLeituras(readings);
			atualizarTituloGraficoHistorico();
			historyModel.setRowCount(0);
			for (LeituraResponseDTO reading : readings.stream()
					.sorted(java.util.Comparator.comparing(LeituraResponseDTO::inicioIntervalo).reversed())
					.toList()) {
				historyModel.addRow(new Object[] {
						reading.id(),
						reading.chaveEvento(),
						reading.inicioIntervalo(),
						reading.fimIntervalo(),
						reading.quantidade(),
						reading.unidade(),
						reading.criadoEm(),
						reading.codigoResponsavelEdicao()
				});
			}
			atualizarBotaoEditarLeitura();
		}, exception -> exibirErro("Não foi possível carregar o histórico de leituras.", exception));
	}

	private void exportarLeituras() {
		if (!(historyMachine.getSelectedItem() instanceof MaquinaResponseDTO maquina)) {
			exibirErro("Selecione uma máquina antes de exportar as leituras.", null);
			return;
		}
		Path destino = selecionarArquivoCsv("leituras.csv");
		if (destino == null) {
			return;
		}
		PeriodoExibicao periodoExportacao = historyPeriodo;
		exportReadingsButton.setEnabled(false);
		runAsync(() -> {
			List<LeituraResponseDTO> leituras =
					api.listarLeituras(maquina.id(), periodoExportacao.segundos());
			return ExportadorCsv.exportarLeituras(destino, maquina, leituras);
		}, arquivo -> {
			atualizarBotaoExportarLeituras();
			JOptionPane.showMessageDialog(this, "Leituras exportadas para:\n" + arquivo,
					"Exportação concluída", JOptionPane.INFORMATION_MESSAGE);
		}, exception -> {
			atualizarBotaoExportarLeituras();
			exibirErro("Não foi possível exportar as leituras.", exception);
		});
	}

	private void atualizarBotaoExportarLeituras() {
		exportReadingsButton.setEnabled(historyMachine.getSelectedItem() instanceof MaquinaResponseDTO);
	}

	private void atualizarTituloGraficoHistorico() {
		if (historyMachine.getSelectedItem() instanceof MaquinaResponseDTO maquina) {
			historyChartTitle.setText("Quantidade por intervalo — " + maquina.nome()
					+ " (" + historyPeriodo.rotuloCompleto() + ")");
		} else {
			historyChartTitle.setText("Quantidade por intervalo — " + historyPeriodo.rotuloCompleto());
		}
	}

	private void importarLeiturasCsv() {
		JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle("Importar leituras CSV");
		if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		Path origem = chooser.getSelectedFile().toPath();
		importCsvButton.setEnabled(false);
		runAsync(() -> {
			Map<Long, Maquina> maquinasPorId = new java.util.LinkedHashMap<>();
			for (MaquinaResponseDTO maquinaDto : machines) {
				Maquina maquina = new Maquina();
				maquina.setId(maquinaDto.id());
				maquina.setNome(maquinaDto.nome());
				maquina.setUnidade(maquinaDto.unidade());
				maquina.setLimiteMin(maquinaDto.limiteMin());
				maquina.setIntervaloSeg(maquinaDto.intervaloSeg());
				maquinasPorId.put(maquinaDto.id(), maquina);
			}
			ResultadoImportacao resultado = new FonteLeituraCsv(origem, maquinasPorId).ler();
			List<LinhaRejeitada> rejeitadas = new ArrayList<>(resultado.linhasRejeitadas());
			int importadas = 0;
			for (com.industria.monitor.model.Leitura leitura : resultado.leiturasImportadas()) {
				try {
					api.cadastrarLeitura(new LeituraRequestDTO(
							leitura.getMaquina().getId(),
							leitura.getInicioIntervalo(),
							leitura.getFimIntervalo(),
							leitura.getQuantidade(),
							leitura.getUnidade(),
							leitura.getChaveEvento()));
					importadas++;
				} catch (Exception exception) {
					rejeitadas.add(new LinhaRejeitada(
							0, leitura.getChaveEvento(), "Não enviado à API: " + exception.getMessage()));
				}
			}
			return new Object[] { importadas, rejeitadas };
		}, valor -> {
			importCsvButton.setEnabled(true);
			Object[] dados = (Object[]) valor;
			int importadas = (Integer) dados[0];
			@SuppressWarnings("unchecked")
			List<LinhaRejeitada> rejeitadas = (List<LinhaRejeitada>) dados[1];
			rejectedImportModel.setRowCount(0);
			for (LinhaRejeitada rejeitada : rejeitadas) {
				rejectedImportModel.addRow(new Object[] {
						rejeitada.numeroLinha() == 0 ? "API" : rejeitada.numeroLinha(),
						rejeitada.conteudo(),
						rejeitada.motivo()
				});
			}
			JOptionPane.showMessageDialog(this,
					importadas + " leitura(s) importada(s). "
							+ rejeitadas.size() + " registro(s) rejeitado(s).",
					"Importação concluída", JOptionPane.INFORMATION_MESSAGE);
			atualizarPainel();
		}, exception -> {
			importCsvButton.setEnabled(true);
			exibirErro("Não foi possível importar o arquivo CSV.", exception);
		});
	}

	private void salvarConfiguracoes() {
		JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle("Salvar configurações binárias");
		chooser.setSelectedFile(Path.of("monitor-config.dat").toFile());
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		Path destino = chooser.getSelectedFile().toPath();
		saveConfigButton.setEnabled(false);
		runAsync(() -> {
			ConfiguracaoMonitoramentoDTO atual = api.buscarConfiguracoes();
			ConfiguracaoMonitoramento configuracao = new ConfiguracaoMonitoramento(
					atual.janelaIndicadoresSegundos(),
					atual.limiteAusenciaSegundos(),
					atual.maquinas());
			GerenciadorConfiguracoes.gravar(destino, configuracao);
			return destino;
		}, arquivo -> {
			saveConfigButton.setEnabled(true);
			JOptionPane.showMessageDialog(this,
					"Configurações gravadas em:\n" + arquivo,
					"Configuração salva", JOptionPane.INFORMATION_MESSAGE);
		}, exception -> {
			saveConfigButton.setEnabled(true);
			exibirErro("Não foi possível salvar as configurações.", exception);
		});
	}

	private void restaurarConfiguracoes() {
		JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle("Restaurar configurações binárias");
		if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		Path origem = chooser.getSelectedFile().toPath();
		loadConfigButton.setEnabled(false);
		runAsync(() -> GerenciadorConfiguracoes.recuperar(origem), configuracao -> {
			loadConfigButton.setEnabled(true);
			aplicarConfiguracaoRecuperada(configuracao);
		}, exception -> {
			loadConfigButton.setEnabled(true);
			exibirErro("Não foi possível recuperar as configurações.", exception);
		});
	}

	private void carregarJanelaIndicadores() {
		runAsync(api::buscarConfiguracoes, configuracoes -> {
			windowField.setText(Integer.toString(configuracoes.janelaIndicadoresSegundos()));
			absenceField.setText(Integer.toString(configuracoes.limiteAusenciaSegundos()));
			atualizarTextosJanela(configuracoes.janelaIndicadoresSegundos());
		}, exception -> exibirErro("Não foi possível consultar as configurações.", exception));
	}

	private void aplicarJanelaIndicadores() {
		try {
			int segundos = Integer.parseInt(windowField.getText().trim());
			int limiteAusencia = Integer.parseInt(absenceField.getText().trim());
			if (segundos <= 0 || limiteAusencia <= 0) {
				throw new IllegalArgumentException("Os limites devem ser maiores que zero.");
			}
			applyWindowButton.setEnabled(false);
			runAsync(
					() -> api.alterarConfiguracoes(
							new ConfiguracaoMonitoramentoDTO(segundos, limiteAusencia, null)),
					aplicada -> {
						applyWindowButton.setEnabled(true);
						windowField.setText(Integer.toString(aplicada.janelaIndicadoresSegundos()));
						absenceField.setText(Integer.toString(aplicada.limiteAusenciaSegundos()));
						atualizarTextosJanela(aplicada.janelaIndicadoresSegundos());
						JOptionPane.showMessageDialog(this,
								"Configurações de monitoramento aplicadas.",
								"Configuração aplicada", JOptionPane.INFORMATION_MESSAGE);
						atualizarPainel();
					},
					exception -> {
						applyWindowButton.setEnabled(true);
						exibirErro("Não foi possível alterar a janela de indicadores.", exception);
					});
		} catch (IllegalArgumentException exception) {
			exibirErro("Informe uma janela válida em segundos.", exception);
		}
	}

	private void aplicarConfiguracaoRecuperada(ConfiguracaoMonitoramento configuracao) {
		runAsync(
				() -> api.alterarConfiguracoes(new ConfiguracaoMonitoramentoDTO(
						configuracao.janelaIndicadoresSegundos(),
						configuracao.limiteAusenciaSegundos(),
						configuracao.maquinas())),
				aplicada -> {
					windowField.setText(Integer.toString(aplicada.janelaIndicadoresSegundos()));
					absenceField.setText(Integer.toString(aplicada.limiteAusenciaSegundos()));
					atualizarTextosJanela(aplicada.janelaIndicadoresSegundos());
					StringBuilder resumo = new StringBuilder();
					resumo.append("Arquivo válido e configurações aplicadas.\n")
							.append("Versão: ").append(ConfiguracaoMonitoramento.VERSAO_ATUAL).append("\n")
							.append("Janela: ").append(aplicada.janelaIndicadoresSegundos()).append(" segundos\n")
							.append("Ausência: ").append(aplicada.limiteAusenciaSegundos()).append(" segundos\n")
							.append("Máquinas atualizadas: ").append(configuracao.maquinas().size());
					JOptionPane.showMessageDialog(this, resumo.toString(),
							"Configuração recuperada", JOptionPane.INFORMATION_MESSAGE);
					atualizarPainel();
				},
				exception -> exibirErro("O arquivo foi recuperado, mas as configurações não puderam ser aplicadas.",
						exception));
	}

	private void exportarIndicadores() {
		if (machines.isEmpty() || machines.size() != overviewIndicators.size()) {
			exibirErro("Atualize o painel antes de exportar os indicadores.", null);
			return;
		}
		Path destino = selecionarArquivoCsv("indicadores.csv");
		if (destino == null) {
			return;
		}
		List<MaquinaResponseDTO> maquinas = List.copyOf(machines);
		List<IndicadorProducaoResponseDTO> indicadores = List.copyOf(overviewIndicators);
		exportIndicatorsButton.setEnabled(false);
		runAsync(() -> ExportadorCsv.exportarIndicadores(destino, maquinas, indicadores), arquivo -> {
			exportIndicatorsButton.setEnabled(true);
			JOptionPane.showMessageDialog(this, "Indicadores exportados para:\n" + arquivo,
					"Exportação concluída", JOptionPane.INFORMATION_MESSAGE);
		}, exception -> {
			exportIndicatorsButton.setEnabled(true);
			exibirErro("Não foi possível exportar os indicadores.", exception);
		});
	}

	private Path selecionarArquivoCsv(String nomePadrao) {
		JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle("Exportar dados para CSV");
		chooser.setSelectedFile(Path.of(nomePadrao).toFile());
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return null;
		}

		Path destino = chooser.getSelectedFile().toPath();
		if (!destino.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv")) {
			destino = destino.resolveSibling(destino.getFileName() + ".csv");
		}
		if (Files.exists(destino)
				&& JOptionPane.showConfirmDialog(this, "O arquivo já existe. Deseja substituí-lo?",
						"Confirmar substituição", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
						!= JOptionPane.YES_OPTION) {
			return null;
		}
		return destino;
	}

	private void alternarSimulacao() {
		if (simulador.isExecutando()) {
			simulador.parar();
			simulationButton.setText("Iniciar simulação");
			simulationStatus.setText("Simulação parada");
			return;
		}
		if (preparandoSimulacao) {
			return;
		}
		preparandoSimulacao = true;
		simulationButton.setEnabled(false);
		runAsync(simulador::garantirMaquinas, maquinas -> {
			preparandoSimulacao = false;
			simulationButton.setEnabled(true);
			try {
				simulador.iniciar(
						maquinas,
						mensagem -> SwingUtilities.invokeLater(() -> simulationStatus.setText(mensagem)),
						exception -> SwingUtilities.invokeLater(() -> {
							LOGGER.log(Level.WARNING, "Falha no envio periódico do simulador", exception);
							simulationStatus.setText("Falha no envio; nova tentativa em 60 segundos: "
									+ exception.getMessage());
						}));
				simulationButton.setText("Parar simulação");
				simulationStatus.setText("Simulação ativa: três máquinas enviam a cada 60 segundos; uma fica sem envio.");
			} catch (RuntimeException exception) {
				exibirErro("Não foi possível iniciar o simulador.", exception);
			}
		}, exception -> {
			preparandoSimulacao = false;
			simulationButton.setEnabled(true);
			exibirErro("Não foi possível preparar as máquinas da simulação.", exception);
		});
	}

	private void gerarDataset() {
		if (preparandoSimulacao) {
			return;
		}
		preparandoSimulacao = true;
		generateDatasetButton.setEnabled(false);
		runAsync(() -> {
			Map<CenarioSimulacao, MaquinaResponseDTO> maquinas = simulador.garantirMaquinas();
			List<SimuladorMaquina.LeituraSimulada> leituras =
					new FonteLeituraSimulacao(simulador, maquinas).ler();
			Path brutas = simulador.exportarConjuntoDe100(
					leituras, Path.of("dados", "leituras_sinteticas.csv"));
			Path tratadas = simulador.exportarConjuntoTratado(
					leituras, Path.of("dados", "leituras_tratadas.csv"));
			return List.of(brutas, tratadas);
		}, arquivos -> {
			preparandoSimulacao = false;
			generateDatasetButton.setEnabled(true);
			datasetStatus.setText("100 leituras brutas e tratadas gravadas em dados/");
		}, exception -> {
			preparandoSimulacao = false;
			generateDatasetButton.setEnabled(true);
			exibirErro("Não foi possível gerar o conjunto sintético.", exception);
		});
	}

	private void atualizarResumo() {
		long normal = overviewIndicators.stream().filter(item -> item.status() == StatusProducao.NORMAL).count();
		long attention = overviewIndicators.stream().filter(item -> item.status() != StatusProducao.NORMAL).count();
		long activeAlerts = alerts.stream().filter(item -> item.estado() != EstadoAlerta.RESOLVIDO).count();
		machineCount.setText(Integer.toString(machines.size()));
		normalCount.setText(Long.toString(normal));
		attentionCount.setText(Long.toString(attention));
		activeAlertCount.setText(Long.toString(activeAlerts));
	}

	private void carregarTrabalhadores() {
		runAsync(api::listarTrabalhadores, carregados -> {
			workers = carregados;
			workerModel.setRowCount(0);
			for (TrabalhadorResponseDTO trabalhador : workers) {
				workerModel.addRow(new Object[] {
						trabalhador.id(),
						trabalhador.codigo(),
						trabalhador.nome(),
						trabalhador.perfil(),
						trabalhador.ativo() ? "ATIVO" : "DESATIVADO"
				});
			}
			atualizarAcoesTrabalhador();
		}, exception -> exibirErro("Não foi possível carregar os trabalhadores.", exception));
	}

	private void cadastrarTrabalhador() {
		JTextField codigo = formField("Código único");
		JTextField nome = formField("Nome completo");
		javax.swing.JPasswordField senha = new javax.swing.JPasswordField(24);
		JComboBox<PerfilTrabalhador> perfil = comboPerfil(PerfilTrabalhador.TRABALHADOR);
		JPanel form = formPanel(
				"Código do trabalhador", codigo,
				"Nome", nome,
				"Senha (mínimo 12 caracteres)", senha,
				"Perfil", perfil);
		if (JOptionPane.showConfirmDialog(this, form, "Cadastrar trabalhador",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			String senhaInformada = new String(senha.getPassword());
			TrabalhadorRequestDTO request = new TrabalhadorRequestDTO(
					required(codigo.getText(), "Informe o código."),
					required(nome.getText(), "Informe o nome."),
					senhaInformada,
					(PerfilTrabalhador) perfil.getSelectedItem(),
					true);
			runAsync(() -> api.cadastrarTrabalhador(request), ignored -> carregarTrabalhadores(),
					exception -> exibirErro("Não foi possível cadastrar o trabalhador.", exception));
		} catch (IllegalArgumentException exception) {
			exibirErro("Confira os dados do trabalhador.", exception);
		}
	}

	private void editarTrabalhadorSelecionado() {
		TrabalhadorResponseDTO trabalhador = trabalhadorSelecionado();
		if (trabalhador == null) {
			return;
		}
		JTextField codigo = formField(trabalhador.codigo());
		JTextField nome = formField(trabalhador.nome());
		javax.swing.JPasswordField senha = new javax.swing.JPasswordField(24);
		JComboBox<PerfilTrabalhador> perfil = comboPerfil(trabalhador.perfil());
		JPanel form = formPanel(
				"Código", codigo,
				"Nome", nome,
				"Nova senha (deixe vazia para manter)", senha,
				"Perfil", perfil);
		if (JOptionPane.showConfirmDialog(this, form, "Editar trabalhador",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			TrabalhadorRequestDTO request = new TrabalhadorRequestDTO(
					required(codigo.getText(), "Informe o código."),
					required(nome.getText(), "Informe o nome."),
					new String(senha.getPassword()),
					(PerfilTrabalhador) perfil.getSelectedItem(),
					null);
			runAsync(() -> api.atualizarTrabalhador(trabalhador.id(), request),
					ignored -> carregarTrabalhadores(),
					exception -> exibirErro("Não foi possível editar o trabalhador.", exception));
		} catch (IllegalArgumentException exception) {
			exibirErro("Confira os dados do trabalhador.", exception);
		}
	}

	private void alternarAtivoTrabalhadorSelecionado() {
		TrabalhadorResponseDTO trabalhador = trabalhadorSelecionado();
		if (trabalhador == null) {
			return;
		}
		String acao = trabalhador.ativo() ? "desativar" : "reativar";
		if (JOptionPane.showConfirmDialog(this,
				"Confirma " + acao + " a conta de " + trabalhador.nome()
						+ "? Os registros históricos serão preservados.",
				"Confirmar alteração", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
				!= JOptionPane.YES_OPTION) {
			return;
		}
		runAsync(() -> trabalhador.ativo()
						? api.desativarTrabalhador(trabalhador.id())
						: api.ativarTrabalhador(trabalhador.id()),
				ignored -> carregarTrabalhadores(),
				exception -> exibirErro("Não foi possível alterar o acesso do trabalhador.", exception));
	}

	private JComboBox<PerfilTrabalhador> comboPerfil(PerfilTrabalhador selecionado) {
		JComboBox<PerfilTrabalhador> perfil = new JComboBox<>(PerfilTrabalhador.values());
		perfil.setSelectedItem(selecionado);
		perfil.setRenderer((list, value, index, selected, focused) ->
				new JLabel(value == PerfilTrabalhador.ADMIN ? "Administrador" : "Trabalhador"));
		return perfil;
	}

	private TrabalhadorResponseDTO trabalhadorSelecionado() {
		int selectedRow = workerTable.getSelectedRow();
		if (selectedRow < 0) {
			return null;
		}
		int modelRow = workerTable.convertRowIndexToModel(selectedRow);
		Long id = ((Number) workerModel.getValueAt(modelRow, 0)).longValue();
		return workers.stream().filter(worker -> worker.id().equals(id)).findFirst().orElse(null);
	}

	private void atualizarAcoesTrabalhador() {
		TrabalhadorResponseDTO selecionado = trabalhadorSelecionado();
		editWorkerButton.setEnabled(selecionado != null);
		toggleWorkerButton.setEnabled(selecionado != null);
		if (selecionado != null) {
			toggleWorkerButton.setText(selecionado.ativo() ? "Desativar conta" : "Reativar conta");
		}
	}

	private void abrirCadastroMaquina() {
		JTextField name = formField("Ex.: Prensa hidráulica 01");
		JTextField unit = formField("Ex.: peças/min");
		JTextField minimum = formField("Ex.: 25");
		JTextField interval = formField("60");
		JTextField maximum = formField("Opcional");
		JTextField maintenanceDate = formField("AAAA-MM-DD (opcional)");
		JTextField maintenanceLead = formField("7");
		JPanel form = formPanel(
				"Nome da máquina", name,
				"Unidade de produção", unit,
				"Limite mínimo", minimum,
				"Intervalo de leitura (segundos)", interval,
				"Limite de superprodução (opcional)", maximum,
				"Data da manutenção programada (AAAA-MM-DD, opcional)", maintenanceDate,
				"Antecedência do alerta de manutenção (dias)", maintenanceLead);

		if (JOptionPane.showConfirmDialog(this, form, "Cadastrar máquina",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			String machineName = required(name.getText(), "Informe o nome da máquina.");
			String machineUnit = required(unit.getText(), "Informe a unidade de produção.");
			var request = new MaquinaRequestDTO(
					machineName,
					machineUnit,
					new java.math.BigDecimal(required(minimum.getText(), "Informe o limite mínimo.").replace(',', '.')),
					new java.math.BigDecimal(required(interval.getText(), "Informe o intervalo.").replace(',', '.')),
					decimalOpcional(maximum.getText()),
					dataOpcional(maintenanceDate.getText()),
					Integer.parseInt(required(maintenanceLead.getText(),
							"Informe a antecedência do alerta de manutenção.")));
			runAsync(() -> {
				api.cadastrarMaquina(request);
				return null;
			}, ignored -> {
				JOptionPane.showMessageDialog(this, "Máquina cadastrada com sucesso.", "Cadastro concluído",
						JOptionPane.INFORMATION_MESSAGE);
				atualizarPainel();
			}, exception -> exibirErro("Não foi possível cadastrar a máquina.", exception));
		} catch (IllegalArgumentException exception) {
			exibirErro("Confira os valores informados.", exception);
		}
	}

	private void editarMaquinaSelecionada() {
		int selectedRow = machineTable.getSelectedRow();
		if (selectedRow < 0) {
			return;
		}
		int modelRow = machineTable.convertRowIndexToModel(selectedRow);
		Long machineId = ((Number) machineModel.getValueAt(modelRow, 0)).longValue();
		MaquinaResponseDTO maquina = machines.stream()
				.filter(item -> item.id().equals(machineId))
				.findFirst()
				.orElse(null);
		if (maquina == null) {
			exibirErro("Atualize a lista antes de editar a máquina.", null);
			return;
		}

		JTextField newId = formField(maquina.id().toString());
		JTextField name = formField(maquina.nome());
		JTextField unit = formField(maquina.unidade());
		JTextField minimum = formField(maquina.limiteMin().toPlainString());
		JTextField interval = formField(maquina.intervaloSeg().toPlainString());
		JTextField maximum = formField(maquina.limiteSuperproducao() == null
				? "" : maquina.limiteSuperproducao().toPlainString());
		maximum.setToolTipText("Deixe em branco para desativar o alerta de superprodução.");
		JTextField maintenanceDate = formField(maquina.manutencaoProgramadaEm() == null
				? "" : maquina.manutencaoProgramadaEm().toString());
		JTextField maintenanceLead = formField(Integer.toString(maquina.antecedenciaManutencaoDias()));
		JPanel form = formPanel(
				"ID", newId,
				"Nome", name,
				"Unidade", unit,
				"Limite mínimo", minimum,
				"Limite máximo (opcional)", maximum,
				"Intervalo de leitura (segundos)", interval,
				"Data da manutenção programada (AAAA-MM-DD, opcional)", maintenanceDate,
				"Antecedência do alerta (dias)", maintenanceLead);
		JScrollPane scrollForm = new JScrollPane(form);
		scrollForm.setPreferredSize(new Dimension(480, 420));
		scrollForm.setBorder(BorderFactory.createEmptyBorder());

		if (JOptionPane.showConfirmDialog(this, scrollForm, "Editar máquina",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			MaquinaRequestDTO request = new MaquinaRequestDTO(
					required(name.getText(), "Informe o nome da máquina."),
					required(unit.getText(), "Informe a unidade."),
					new BigDecimal(required(minimum.getText(), "Informe o limite mínimo.").replace(',', '.')),
					new BigDecimal(required(interval.getText(), "Informe o intervalo.").replace(',', '.')),
					decimalOpcional(maximum.getText()),
					dataOpcional(maintenanceDate.getText()),
					Integer.parseInt(required(maintenanceLead.getText(),
							"Informe a antecedência do alerta.")),
					api.codigoTrabalhadorAtual(),
					Long.valueOf(required(newId.getText(), "Informe o ID da máquina.")));
			runAsync(() -> api.atualizarMaquina(machineId, request), ignored -> atualizarPainel(),
					exception -> exibirErro("Não foi possível editar a máquina.", exception));
		} catch (IllegalArgumentException exception) {
			exibirErro("Confira os dados da máquina.", exception);
		}
	}

	private void excluirMaquinaSelecionada() {
		int selectedRow = machineTable.getSelectedRow();
		if (selectedRow < 0) {
			return;
		}
		int modelRow = machineTable.convertRowIndexToModel(selectedRow);
		Long machineId = ((Number) machineModel.getValueAt(modelRow, 0)).longValue();
		String machineName = Objects.toString(machineModel.getValueAt(modelRow, 1), "");
		if (JOptionPane.showConfirmDialog(this,
				"Excluir \"" + machineName + "\" e todas as leituras e alertas associados?",
				"Confirmar exclusão", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
				!= JOptionPane.YES_OPTION) {
			return;
		}
		String codigo = api.codigoTrabalhadorAtual();
		runAsync(() -> {
			api.excluirMaquina(machineId, codigo);
			return null;
		}, ignored -> atualizarPainel(),
				exception -> exibirErro("Não foi possível excluir a máquina.", exception));
	}

	private void excluirLeituraSelecionada() {
		int selectedRow = historyTable.getSelectedRow();
		if (selectedRow < 0) {
			return;
		}
		int modelRow = historyTable.convertRowIndexToModel(selectedRow);
		Long readingId = ((Number) historyModel.getValueAt(modelRow, 0)).longValue();
		if (JOptionPane.showConfirmDialog(this, "Excluir a leitura #" + readingId + "?",
				"Confirmar exclusão", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
				!= JOptionPane.YES_OPTION) {
			return;
		}
		String codigo = api.codigoTrabalhadorAtual();
		runAsync(() -> {
			api.excluirLeitura(readingId, codigo);
			return null;
		}, ignored -> atualizarPainel(),
				exception -> exibirErro("Não foi possível excluir a leitura.", exception));
	}

	private void editarLeituraSelecionada() {
		int selectedRow = historyTable.getSelectedRow();
		if (selectedRow < 0 || !(historyMachine.getSelectedItem() instanceof MaquinaResponseDTO maquina)) {
			return;
		}
		int modelRow = historyTable.convertRowIndexToModel(selectedRow);
		Long readingId = ((Number) historyModel.getValueAt(modelRow, 0)).longValue();
		String eventKey = Objects.toString(historyModel.getValueAt(modelRow, 1), "");
		LocalDateTime startValue = (LocalDateTime) historyModel.getValueAt(modelRow, 2);
		LocalDateTime endValue = (LocalDateTime) historyModel.getValueAt(modelRow, 3);
		BigDecimal quantityValue = (BigDecimal) historyModel.getValueAt(modelRow, 4);
		String unitValue = Objects.toString(historyModel.getValueAt(modelRow, 5), "");

		JTextField newId = formField(readingId.toString());
		JTextField quantity = formField(quantityValue.toPlainString());
		JTextField start = formField(startValue.format(REQUEST_FORMAT));
		JTextField end = formField(endValue.format(REQUEST_FORMAT));
		JTextField unit = formField(unitValue);
		JPanel form = formPanel(
				"ID", newId,
				"Máquina", formField(maquina.nome()),
				"Quantidade", quantity,
				"Início do intervalo (AAAA-MM-DDTHH:MM:SS)", start,
				"Fim do intervalo (AAAA-MM-DDTHH:MM:SS)", end,
				"Unidade", unit);
		if (JOptionPane.showConfirmDialog(this, form, "Editar leitura",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			LeituraRequestDTO request = new LeituraRequestDTO(
					maquina.id(),
					LocalDateTime.parse(required(start.getText(), "Informe o início."), REQUEST_FORMAT),
					LocalDateTime.parse(required(end.getText(), "Informe o fim."), REQUEST_FORMAT),
					new BigDecimal(required(quantity.getText(), "Informe a quantidade.").replace(',', '.')),
					required(unit.getText(), "Informe a unidade."),
					eventKey,
					api.codigoTrabalhadorAtual(),
					Long.valueOf(required(newId.getText(), "Informe o ID da leitura.")));
			runAsync(() -> api.atualizarLeitura(readingId, request), ignored -> carregarHistorico(),
					exception -> exibirErro("Não foi possível editar a leitura.", exception));
		} catch (IllegalArgumentException exception) {
			exibirErro("Confira os dados da leitura.", exception);
		}
	}

	private BigDecimal decimalOpcional(String value) {
		String normalized = value == null ? "" : value.trim();
		return normalized.isEmpty() ? null : new BigDecimal(normalized.replace(',', '.'));
	}

	private LocalDate dataOpcional(String value) {
		String normalized = value == null ? "" : value.trim();
		return normalized.isEmpty() ? null : LocalDate.parse(normalized);
	}

	private void abrirRegistroLeitura() {
		if (machines.isEmpty()) {
			exibirErro("Cadastre uma máquina antes de registrar leituras.", null);
			return;
		}
		JComboBox<MaquinaResponseDTO> machine = new JComboBox<>(new DefaultComboBoxModel<>(
				machines.toArray(MaquinaResponseDTO[]::new)));
		machine.setRenderer((list, value, index, selected, focused) ->
				new JLabel(value == null ? "" : value.nome() + "  ·  " + value.unidade()));
		JTextField quantity = formField("Ex.: 120");
		LocalDateTime now = HorarioAplicacao.agora().withNano(0);
		JTextField start = formField(now.minusMinutes(1).format(REQUEST_FORMAT));
		JTextField end = formField(now.format(REQUEST_FORMAT));
		JPanel form = formPanel(
				"Máquina", machine,
				"Quantidade produzida", quantity,
				"Início do intervalo (AAAA-MM-DDTHH:MM:SS)", start,
				"Fim do intervalo (AAAA-MM-DDTHH:MM:SS)", end);

		if (JOptionPane.showConfirmDialog(this, form, "Registrar leitura",
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			MaquinaResponseDTO selectedMachine = (MaquinaResponseDTO) machine.getSelectedItem();
			if (selectedMachine == null) {
				throw new IllegalArgumentException("Selecione uma máquina.");
			}
			var request = new LeituraRequestDTO(
					selectedMachine.id(),
					LocalDateTime.parse(required(start.getText(), "Informe o início do intervalo."), REQUEST_FORMAT),
					LocalDateTime.parse(required(end.getText(), "Informe o fim do intervalo."), REQUEST_FORMAT),
					new java.math.BigDecimal(required(quantity.getText(), "Informe a quantidade.").replace(',', '.')),
					selectedMachine.unidade());
			runAsync(() -> {
				api.cadastrarLeitura(request);
				return null;
			}, ignored -> {
				JOptionPane.showMessageDialog(this, "Leitura registrada com sucesso.", "Registro concluído",
						JOptionPane.INFORMATION_MESSAGE);
				atualizarPainel();
			}, exception -> exibirErro("Não foi possível registrar a leitura.", exception));
		} catch (IllegalArgumentException exception) {
			exibirErro("Confira os valores e datas informados.", exception);
		}
	}

	private JTextField formField(String placeholder) {
		JTextField field = new JTextField(placeholder, 24);
		field.setMargin(new Insets(7, 8, 7, 8));
		return field;
	}

	private JPanel formPanel(Object... labelAndFields) {
		JPanel form = new JPanel(new GridLayout(labelAndFields.length / 2, 1, 0, 5));
		form.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		for (int index = 0; index < labelAndFields.length; index += 2) {
			JPanel row = new JPanel(new BorderLayout(0, 4));
			row.setOpaque(false);
			JLabel label = new JLabel((String) labelAndFields[index]);
			label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
			row.add(label, BorderLayout.NORTH);
			row.add((Component) labelAndFields[index + 1], BorderLayout.CENTER);
			form.add(row);
		}
		return form;
	}

	private String required(String value, String message) {
		String normalized = value == null ? "" : value.trim();
		if (normalized.isEmpty()) {
			throw new IllegalArgumentException(message);
		}
		return normalized;
	}

	private void executarAcaoAlerta(AcaoAlerta action) {
		int selectedRow = alertTable.getSelectedRow();
		if (selectedRow < 0 || selectedRow >= alerts.size()) {
			return;
		}
		AlertaResponseDTO alert = alerts.get(alertTable.convertRowIndexToModel(selectedRow));
		JTextArea observations = new JTextArea(4, 24);
		observations.setLineWrap(true);
		observations.setWrapStyleWord(true);
		Object conteudo = action == AcaoAlerta.RECONHECER
				? "Confirma o reconhecimento deste alerta?"
				: formPanel("Observações da intervenção", new JScrollPane(observations));
		if (JOptionPane.showConfirmDialog(
				this, conteudo, tituloAcaoAlerta(action),
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		String textoObservacoes;
		try {
			textoObservacoes = action == AcaoAlerta.RECONHECER
					? "" : required(observations.getText(), "Informe as observações da intervenção.");
		} catch (IllegalArgumentException exception) {
			exibirErro("Dados incompletos para a ação.", exception);
			return;
		}
		runAsync(() -> {
			api.aplicarAcaoAlerta(
					alert.id(), action, api.codigoTrabalhadorAtual(), textoObservacoes);
			return null;
		}, ignored -> atualizarPainel(),
				exception -> exibirErro("Não foi possível atualizar o alerta.", exception));
	}

	private String tituloAcaoAlerta(AcaoAlerta action) {
		return switch (action) {
			case RECONHECER -> "Reconhecer alerta";
			case COLOCAR_EM_MANUTENCAO -> "Colocar máquina em manutenção";
			case RESOLVER -> "Resolver alerta";
		};
	}

	private void atualizarBotoesAlerta() {
		int row = alertTable.getSelectedRow();
		boolean selected = row >= 0 && row < alerts.size();
		AlertaResponseDTO alert = selected ? alerts.get(alertTable.convertRowIndexToModel(row)) : null;
		acknowledgeButton.setEnabled(alert != null && alert.estado() == EstadoAlerta.ABERTO);
		resolveButton.setEnabled(alert != null && alert.estado() != EstadoAlerta.RESOLVIDO);
		maintenanceButton.setEnabled(alert != null
				&& alert.estado() != EstadoAlerta.RESOLVIDO
				&& alert.estado() != EstadoAlerta.EM_MANUTENCAO);
	}

	private void atualizarBotaoEditarMaquina() {
		boolean selected = machineTable.getSelectedRow() >= 0;
		editMachineButton.setEnabled(selected);
		deleteMachineButton.setEnabled(selected);
	}

	private void atualizarBotaoEditarLeitura() {
		boolean selected = historyTable.getSelectedRow() >= 0;
		editReadingButton.setEnabled(selected);
		deleteReadingButton.setEnabled(selected);
	}

	private <T> void runAsync(Callable<T> operation, Consumer<T> onSuccess, Consumer<Exception> onFailure) {
		refreshButton.setEnabled(false);
		SwingWorker<T, Void> worker = new SwingWorker<T, Void>() {
			@Override
			protected T doInBackground() throws Exception {
				return operation.call();
			}

			@Override
			protected void done() {
				activeWorkers.remove(this);
				if (!MonitorDashboard.this.isDisplayable()) {
					return;
				}
				refreshButton.setEnabled(true);
				try {
					onSuccess.accept(get());
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
					onFailure.accept(exception);
				} catch (ExecutionException exception) {
					Throwable cause = exception.getCause();
					LOGGER.log(Level.WARNING, "Falha na comunicação com a API", cause);
					onFailure.accept(cause instanceof Exception
							? (Exception) cause : new Exception("Falha inesperada na operação", cause));
				} catch (RuntimeException exception) {
					LOGGER.log(Level.WARNING, "Falha ao atualizar a interface", exception);
					onFailure.accept(exception);
				}
			}
		};
		activeWorkers.add(worker);
		worker.execute();
	}

	private void exibirErro(String message, Exception exception) {
		String detail = exception == null ? "" : "\n" + exception.getMessage();
		JOptionPane.showMessageDialog(this, message + detail, "Atenção", JOptionPane.ERROR_MESSAGE);
	}

	private String statusLabel(StatusProducao status) {
		return switch (status) {
			case NORMAL -> "NORMAL";
			case BAIXA -> "PRODUÇÃO BAIXA";
			case SUPERPRODUCAO -> "SUPERPRODUÇÃO";
			case SEM_DADOS -> "SEM DADOS";
		};
	}

	private String alertLabel(EstadoAlerta status) {
		return switch (status) {
			case ABERTO -> "ABERTO";
			case RECONHECIDO -> "RECONHECIDO";
			case EM_MANUTENCAO -> "EM MANUTENÇÃO";
			case RESOLVIDO -> "RESOLVIDO";
		};
	}

	private String ruleLabel(TipoRegra rule) {
		return switch (rule) {
			case LIMITE_MINIMO -> "Baixa produção";
			case AUSENCIA_DADOS -> "Sem dados";
			case MANUTENCAO_PROGRAMADA -> "Manutenção programada";
			case SUPERPRODUCAO -> "Superprodução";
		};
	}

	private record Snapshot(
			List<MaquinaResponseDTO> machines,
			List<IndicadorProducaoResponseDTO> overviewIndicators,
			List<IndicadorProducaoResponseDTO> machineIndicators,
			List<AlertaResponseDTO> alerts,
			ConfiguracaoMonitoramentoDTO configuracoes,
			List<VersaoSistemaResponseDTO> versoes,
			PeriodoExibicao overviewPeriodo,
			PeriodoExibicao machinesPeriodo,
			PeriodoExibicao alertsPeriodo) {}

	private enum PeriodoExibicao {
		ULTIMO_MINUTO(60, "1 min", "último minuto"),
		ULTIMA_HORA(3_600, "1 h", "última hora"),
		ULTIMO_DIA(86_400, "1 dia", "último dia"),
		ULTIMA_SEMANA(604_800, "1 sem", "última semana"),
		ULTIMO_MES(2_592_000, "1 mês", "último mês"),
		ULTIMO_ANO(31_536_000, "1 ano", "último ano");

		private final int segundos;
		private final String rotuloCurto;
		private final String rotuloCompleto;

		PeriodoExibicao(int segundos, String rotuloCurto, String rotuloCompleto) {
			this.segundos = segundos;
			this.rotuloCurto = rotuloCurto;
			this.rotuloCompleto = rotuloCompleto;
		}

		int segundos() {
			return segundos;
		}

		String rotuloCurto() {
			return rotuloCurto;
		}

		String rotuloCompleto() {
			return rotuloCompleto;
		}

		@Override
		public String toString() {
			return rotuloCompleto;
		}
	}

	private static class StatusRenderer extends DefaultTableCellRenderer {
		private final int statusColumn;

		private StatusRenderer(int statusColumn) {
			this.statusColumn = statusColumn;
			setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 9));
		}

		@Override
		public Component getTableCellRendererComponent(
				JTable table, Object value, boolean selected, boolean focused, int row, int column) {
			super.getTableCellRendererComponent(table, value, selected, focused, row, column);
			setForeground(new Color(42, 55, 74));
			if (!selected && column == statusColumn && value != null) {
				String text = value.toString();
				if (text.contains("NORMAL") || text.equals("RESOLVIDO")) {
					setForeground(new Color(12, 132, 91));
				} else if (text.contains("EM MANUTENÇÃO")) {
					setForeground(BLUE);
				} else if (text.contains("BAIXA")) {
					setForeground(new Color(190, 92, 12));
				} else if (text.contains("ABERTO")) {
					setForeground(new Color(255, 0, 0));
				} else if (text.contains("SUPERPRODUÇÃO")) {
					setForeground(BLUE);
				} else if (text.contains("SEM DADOS")) {
					setForeground(new Color(183, 57, 68));
				} else if (text.contains("RECONHECIDO")) {
					setForeground(new Color(0, 0, 0));
				}
				setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
			}
			return this;
		}
	}
}
