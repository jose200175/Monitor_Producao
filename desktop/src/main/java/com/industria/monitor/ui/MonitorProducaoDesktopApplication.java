package com.industria.monitor.ui;

import java.awt.Color;
import java.awt.Dialog;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.Dimension;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import java.util.Arrays;

import com.industria.monitor.client.MonitorApiClient;
import com.industria.monitor.config.LocalEnvironment;

/**
 * Inicializa a interface Swing, autentica o trabalhador e abre o painel.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
* @author Jhony Menezes Reis
* @author João Pedro Rodrigues de Azevedo​
* @author Jonas Francisco Nascimento Bomfim​
* @author José Santos do Nascimento Neto
* @author Thirzá Larissa Azevedo de Menezes Granja
* @author Jhony Menezes Reis
* @author João Pedro Rodrigues de Azevedo​
* @author Jonas Francisco Nascimento Bomfim​
* @author José Santos do Nascimento Neto
* @author Thirzá Larissa Azevedo de Menezes Granja
 */
public class MonitorProducaoDesktopApplication {

	private static final Logger LOGGER = Logger.getLogger(MonitorProducaoDesktopApplication.class.getName());

	private MonitorProducaoDesktopApplication() {}

	/**
	 * Agenda a inicialização da interface na thread de eventos do Swing.
	 *
	 * @param args argumentos de inicialização
	 */
	public static void main(String[] args) {
		EventQueue.invokeLater(() -> {
			try {
				String apiUrl = LocalEnvironment.resolve(
						"monitor.api.url", "MONITOR_API_URL", "http://localhost:8080/");
				UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
				UIManager.put("Button.disabledText", new Color(20, 33, 54));
				MonitorApiClient api = new MonitorApiClient(apiUrl);
				if (autenticar(api)) {
					abrirDashboard(api);
				}
			} catch (Exception exception) {
				LOGGER.log(Level.SEVERE, "Não foi possível iniciar o painel de produção", exception);
				JOptionPane.showMessageDialog(
						null,
						"Não foi possível iniciar a interface: " + exception.getMessage(),
						"Falha ao iniciar",
						JOptionPane.ERROR_MESSAGE);
			}
		});
	}

	private static void abrirDashboard(MonitorApiClient api) {
		new MonitorDashboard(api, () -> {
			if (autenticar(api)) {
				abrirDashboard(api);
			}
		}).setVisible(true);
	}

	private static boolean autenticar(MonitorApiClient api) {
		JTextField codigo = new JTextField(22);
		JPasswordField senha = new JPasswordField(22);
		JPanel form = new JPanel(new GridLayout(0, 1, 0, 6));
		form.add(new javax.swing.JLabel("Código do trabalhador"));
		form.add(codigo);
		form.add(new javax.swing.JLabel("Senha"));
		form.add(senha);
		JLabel status = new JLabel(" ");
		status.setForeground(new Color(183, 57, 68));
		status.setPreferredSize(new Dimension(340, 28));
		JButton entrar = new JButton("Entrar");
		boolean[] autenticado = { false };
		JDialog dialog = new JDialog(
				(Frame) null, "Entrar no Monitor de Produção", Dialog.ModalityType.APPLICATION_MODAL);
		dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

		JPanel conteudo = new JPanel(new java.awt.BorderLayout(0, 12));
		conteudo.setBorder(BorderFactory.createEmptyBorder(16, 18, 12, 18));
		conteudo.add(form, java.awt.BorderLayout.CENTER);
		conteudo.add(status, java.awt.BorderLayout.SOUTH);
		JPanel acoes = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
		acoes.add(entrar);
		JPanel raiz = new JPanel(new java.awt.BorderLayout(0, 8));
		raiz.add(conteudo, java.awt.BorderLayout.CENTER);
		raiz.add(acoes, java.awt.BorderLayout.SOUTH);
		dialog.setContentPane(raiz);
		dialog.getRootPane().setDefaultButton(entrar);
		dialog.setMinimumSize(new Dimension(420, 240));
		dialog.setResizable(false);
		dialog.setAlwaysOnTop(true);
		dialog.pack();
		dialog.setLocationRelativeTo(null);

		entrar.addActionListener(event -> {
			char[] senhaInserida = senha.getPassword();
			try {
				api.autenticar(codigo.getText(), new String(senhaInserida));
				autenticado[0] = true;
				dialog.dispose();
			} catch (Exception exception) {
				if (exception instanceof InterruptedException) {
					Thread.currentThread().interrupt();
					dialog.dispose();
					return;
				}
				status.setText("Falha no login. Confira os dados e a conexão.");
				status.setToolTipText(exception.getMessage());
				senha.setText("");
				senha.requestFocusInWindow();
			} finally {
				Arrays.fill(senhaInserida, '\0');
			}
		});
		dialog.setVisible(true);
		return autenticado[0];
	}
}
