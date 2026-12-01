package com.industria.monitor.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.industria.monitor.dto.alerta.AlertaResponseDTO;
import com.industria.monitor.dto.common.AlterarIdRequestDTO;
import com.industria.monitor.dto.common.ResponsavelRequestDTO;
import com.industria.monitor.dto.configuracao.ConfiguracaoMonitoramentoDTO;
import com.industria.monitor.dto.leitura.LeituraRequestDTO;
import com.industria.monitor.dto.leitura.LeituraResponseDTO;
import com.industria.monitor.dto.maquina.IndicadorProducaoResponseDTO;
import com.industria.monitor.dto.maquina.MaquinaRequestDTO;
import com.industria.monitor.dto.maquina.MaquinaResponseDTO;
import com.industria.monitor.dto.versao.VersaoSistemaResponseDTO;
import com.industria.monitor.dto.trabalhador.TrabalhadorRequestDTO;
import com.industria.monitor.dto.trabalhador.TrabalhadorResponseDTO;
import com.industria.monitor.model.enums.PerfilTrabalhador;
import com.industria.monitor.model.enums.AcaoAlerta;

/**
 * Cliente HTTP tipado para acessar os recursos da API de monitoramento.
 *
  
 */
public class MonitorApiClient {

	private static final int JANELA_PADRAO_SEGUNDOS = 60;

	private final URI baseUri;
	private final HttpClient httpClient;
	private final ObjectMapper objectMapper;
	private String authorizationHeader;
	private String authenticatedCode;
	private String authenticatedPassword;
	private TrabalhadorResponseDTO authenticatedWorker;

	/**
	 * Cria um cliente para a URL base informada.
	 *
	 * @param baseUrl URL base da API; conexões remotas devem usar HTTPS
	 * @throws IllegalArgumentException se a URL remota não usar HTTPS ou for inválida
	 */
	public MonitorApiClient(String baseUrl) {
		String normalizedUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
		this.baseUri = URI.create(normalizedUrl);
		if (!"https".equalsIgnoreCase(baseUri.getScheme()) && !hostLocal(baseUri.getHost())) {
			throw new IllegalArgumentException("Use HTTPS ao conectar a uma API em outro computador.");
		}
		this.httpClient = HttpClient.newBuilder()
				.connectTimeout(Duration.ofSeconds(3))
				.build();
		this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
	}

	/**
	 * Autentica o trabalhador e armazena as credenciais para as próximas requisições.
	 *
	 * @param codigo código do trabalhador
	 * @param senha senha do trabalhador
	 * @return dados do trabalhador autenticado
	 * @throws IllegalArgumentException se o código ou a senha estiverem vazios
	 * @throws IOException se a API rejeitar a autenticação ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public TrabalhadorResponseDTO autenticar(String codigo, String senha)
			throws IOException, InterruptedException {
		if (codigo == null || codigo.isBlank() || senha == null || senha.isBlank()) {
			throw new IllegalArgumentException("Informe o código do trabalhador e a senha.");
		}
		String header = criarCabecalhoAutenticacao(codigo.trim(), senha);
		TrabalhadorResponseDTO trabalhador = objectMapper.readValue(
				enviar("GET", "auth/me", null, header), TrabalhadorResponseDTO.class);
		authorizationHeader = header;
		authenticatedCode = trabalhador.codigo();
		authenticatedPassword = senha;
		authenticatedWorker = trabalhador;
		return trabalhador;
	}

	/**
	 * Remove as credenciais e os dados do trabalhador autenticado deste cliente.
	 */
	public void encerrarSessao() {
		authorizationHeader = null;
		authenticatedCode = null;
		authenticatedPassword = null;
		authenticatedWorker = null;
	}

	/**
	 * Informa se o trabalhador autenticado é um administrador ativo.
	 *
	 * @return {@code true} quando a sessão pertence a um administrador ativo
	 */
	public boolean isAdmin() {
		return authenticatedWorker != null
				&& authenticatedWorker.perfil() == PerfilTrabalhador.ADMIN
				&& authenticatedWorker.ativo();
	}

	/**
	 * Retorna o código do trabalhador autenticado.
	 *
	 * @return código do trabalhador
	 * @throws IllegalStateException se não houver trabalhador autenticado
	 */
	public String codigoTrabalhadorAtual() {
		if (authenticatedWorker == null) {
			throw new IllegalStateException("O cliente não está autenticado.");
		}
		return authenticatedWorker.codigo();
	}

	/**
	 * Retorna os dados do trabalhador autenticado, se houver.
	 *
	 * @return trabalhador autenticado ou {@code null} quando não há sessão
	 */
	public TrabalhadorResponseDTO trabalhadorAtual() {
		return authenticatedWorker;
	}

	/**
	 * Lista os trabalhadores; exige uma sessão de administrador.
	 *
	 * @return trabalhadores cadastrados
	 * @throws IllegalStateException se a sessão não for de administrador
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public List<TrabalhadorResponseDTO> listarTrabalhadores() throws IOException, InterruptedException {
		exigirAdmin();
		return objectMapper.readValue(
				enviar("GET", "trabalhadores", null),
				new TypeReference<List<TrabalhadorResponseDTO>>() {});
	}

	/**
	 * Cadastra um trabalhador; exige uma sessão de administrador.
	 *
	 * @param trabalhador dados do trabalhador
	 * @return trabalhador cadastrado
	 * @throws IllegalStateException se a sessão não for de administrador
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public TrabalhadorResponseDTO cadastrarTrabalhador(TrabalhadorRequestDTO trabalhador)
			throws IOException, InterruptedException {
		exigirAdmin();
		return objectMapper.readValue(
				enviar("POST", "trabalhadores", trabalhador), TrabalhadorResponseDTO.class);
	}

	/**
	 * Atualiza um trabalhador e renova as credenciais locais se ele for o usuário atual.
	 *
	 * @param id identificador do trabalhador
	 * @param trabalhador dados atualizados
	 * @return trabalhador atualizado
	 * @throws IllegalStateException se a sessão não for de administrador
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public TrabalhadorResponseDTO atualizarTrabalhador(Long id, TrabalhadorRequestDTO trabalhador)
			throws IOException, InterruptedException {
		exigirAdmin();
		TrabalhadorResponseDTO atualizado = objectMapper.readValue(
				enviar("PUT", "trabalhadores/" + id, trabalhador), TrabalhadorResponseDTO.class);
		if (authenticatedWorker != null && authenticatedWorker.id().equals(id)) {
			String novaSenha = trabalhador.senha() == null || trabalhador.senha().isBlank()
					? authenticatedPassword : trabalhador.senha();
			authenticatedCode = atualizado.codigo();
			authenticatedPassword = novaSenha;
			authorizationHeader = criarCabecalhoAutenticacao(authenticatedCode, authenticatedPassword);
			authenticatedWorker = atualizado;
		}
		return atualizado;
	}

	/**
	 * Desativa um trabalhador; exige uma sessão de administrador.
	 *
	 * @param id identificador do trabalhador
	 * @return trabalhador desativado
	 * @throws IllegalStateException se a sessão não for de administrador
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public TrabalhadorResponseDTO desativarTrabalhador(Long id) throws IOException, InterruptedException {
		exigirAdmin();
		return objectMapper.readValue(
				enviar("DELETE", "trabalhadores/" + id, null), TrabalhadorResponseDTO.class);
	}

	/**
	 * Reativa um trabalhador; exige uma sessão de administrador.
	 *
	 * @param id identificador do trabalhador
	 * @return trabalhador reativado
	 * @throws IllegalStateException se a sessão não for de administrador
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public TrabalhadorResponseDTO ativarTrabalhador(Long id) throws IOException, InterruptedException {
		exigirAdmin();
		return objectMapper.readValue(
				enviar("PUT", "trabalhadores/" + id + "/ativar", null), TrabalhadorResponseDTO.class);
	}

	private void exigirAdmin() {
		if (!isAdmin()) {
			throw new IllegalStateException("A gestão de trabalhadores está disponível somente para admins.");
		}
	}

	/**
	 * Lista as máquinas cadastradas.
	 *
	 * @return máquinas disponíveis
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public List<MaquinaResponseDTO> listarMaquinas() throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "maquinas", null),
				new TypeReference<List<MaquinaResponseDTO>>() {});
	}

	/**
	 * Consulta os indicadores da máquina usando a janela de monitoramento configurada.
	 *
	 * @param maquinaId identificador da máquina
	 * @return indicadores de produção
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public IndicadorProducaoResponseDTO buscarIndicadores(Long maquinaId)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "maquinas/" + maquinaId + "/indicadores", null),
				IndicadorProducaoResponseDTO.class);
	}

	/**
	 * Consulta os indicadores da máquina para um período específico.
	 *
	 * @param maquinaId identificador da máquina
	 * @param periodoSegundos duração do período em segundos
	 * @return indicadores de produção
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public IndicadorProducaoResponseDTO buscarIndicadores(Long maquinaId, int periodoSegundos)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "maquinas/" + maquinaId + "/indicadores?periodoSegundos=" + periodoSegundos, null),
				IndicadorProducaoResponseDTO.class);
	}

	/**
	 * Lista os alertas registrados.
	 *
	 * @return alertas do sistema
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public List<AlertaResponseDTO> listarAlertas() throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "alertas", null),
				new TypeReference<List<AlertaResponseDTO>>() {});
	}

	/**
	 * Lista as leituras da máquina sem limitar o intervalo consultado.
	 *
	 * @param maquinaId identificador da máquina
	 * @return leituras da máquina
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public List<LeituraResponseDTO> listarLeituras(Long maquinaId) throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "leituras/maquina/" + maquinaId, null),
				new TypeReference<List<LeituraResponseDTO>>() {});
	}

	/**
	 * Lista as leituras da máquina dentro do período solicitado.
	 *
	 * @param maquinaId identificador da máquina
	 * @param periodoSegundos duração do período em segundos
	 * @return leituras dentro do período
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public List<LeituraResponseDTO> listarLeituras(Long maquinaId, int periodoSegundos)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "leituras/maquina/" + maquinaId + "?periodoSegundos=" + periodoSegundos, null),
				new TypeReference<List<LeituraResponseDTO>>() {});
	}

	/**
	 * Cadastra uma máquina.
	 *
	 * @param maquina dados da máquina
	 * @return máquina cadastrada
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public MaquinaResponseDTO cadastrarMaquina(MaquinaRequestDTO maquina) throws IOException, InterruptedException {
		return objectMapper.readValue(enviar("POST", "maquinas", maquina), MaquinaResponseDTO.class);
	}

	/**
	 * Atualiza os dados de uma máquina.
	 *
	 * @param maquinaId identificador da máquina
	 * @param maquina dados atualizados
	 * @return máquina atualizada
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public MaquinaResponseDTO atualizarMaquina(Long maquinaId, MaquinaRequestDTO maquina)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("PUT", "maquinas/" + maquinaId, maquina), MaquinaResponseDTO.class);
	}

	/**
	 * Altera o identificador de uma máquina após informar o trabalhador responsável.
	 *
	 * @param maquinaId identificador atual
	 * @param novoId identificador desejado
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @return máquina com o identificador atualizado
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public MaquinaResponseDTO alterarIdMaquina(Long maquinaId, Long novoId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		return objectMapper.readValue(enviar("PATCH", "maquinas/" + maquinaId + "/id",
				new AlterarIdRequestDTO(novoId, codigoTrabalhador)), MaquinaResponseDTO.class);
	}

	/**
	 * Exclui uma máquina e informa o trabalhador responsável.
	 *
	 * @param maquinaId identificador da máquina
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public void excluirMaquina(Long maquinaId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		enviar("DELETE", "maquinas/" + maquinaId, new ResponsavelRequestDTO(codigoTrabalhador));
	}

	/**
	 * Cadastra uma leitura de produção.
	 *
	 * @param leitura dados da leitura
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public void cadastrarLeitura(LeituraRequestDTO leitura) throws IOException, InterruptedException {
		enviar("POST", "leituras", leitura);
	}

	/**
	 * Atualiza os dados de uma leitura.
	 *
	 * @param leituraId identificador da leitura
	 * @param leitura dados atualizados
	 * @return leitura atualizada
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public LeituraResponseDTO atualizarLeitura(Long leituraId, LeituraRequestDTO leitura)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("PUT", "leituras/" + leituraId, leitura), LeituraResponseDTO.class);
	}

	/**
	 * Altera o identificador da leitura após informar o trabalhador responsável.
	 *
	 * @param leituraId identificador atual
	 * @param novoId identificador desejado
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @return leitura com o identificador atualizado
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public LeituraResponseDTO alterarIdLeitura(Long leituraId, Long novoId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		return objectMapper.readValue(enviar("PATCH", "leituras/" + leituraId + "/id",
				new AlterarIdRequestDTO(novoId, codigoTrabalhador)), LeituraResponseDTO.class);
	}

	/**
	 * Exclui uma leitura e informa o trabalhador responsável.
	 *
	 * @param leituraId identificador da leitura
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public void excluirLeitura(Long leituraId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		enviar("DELETE", "leituras/" + leituraId, new ResponsavelRequestDTO(codigoTrabalhador));
	}

	/**
	 * Lista as versões salvas do estado do sistema.
	 *
	 * @return versões disponíveis, em ordem definida pela API
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public List<VersaoSistemaResponseDTO> listarVersoes() throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "versoes", null),
				new TypeReference<List<VersaoSistemaResponseDTO>>() {});
	}

	/**
	 * Restaura uma versão do sistema e informa o trabalhador responsável.
	 *
	 * @param versaoId identificador da versão
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public void restaurarVersao(Long versaoId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		enviar("POST", "versoes/" + versaoId + "/restaurar",
				new ResponsavelRequestDTO(codigoTrabalhador));
	}

	/**
	 * Aplica uma ação a um alerta.
	 *
	 * @param alertaId identificador do alerta
	 * @param acao ação a aplicar
	 * @param codigoTrabalhador código do trabalhador responsável
	 * @param observacoes observações da intervenção, se aplicáveis
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public void aplicarAcaoAlerta(
			Long alertaId, AcaoAlerta acao, String codigoTrabalhador, String observacoes)
			throws IOException, InterruptedException {
		// HashMap aceita valores nulos; Map.of lançaria NullPointerException.
		// O servidor responde 400 com a mensagem de validação adequada.
		Map<String, Object> corpo = new HashMap<>();
		corpo.put("acao", acao == null ? null : acao.name());
		corpo.put("codigoTrabalhador", codigoTrabalhador);
		corpo.put("observacoes", observacoes == null ? "" : observacoes);
		enviar("PATCH", "alertas/" + alertaId, corpo);
	}

	/**
	 * Consulta a janela padrão de indicadores configurada na API.
	 *
	 * @return duração da janela em segundos
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public int buscarJanelaIndicadoresSegundos() throws IOException, InterruptedException {
		byte[] resposta = enviar("GET", "configuracoes", null);
		return lerJanelaIndicadoresSegundos(resposta);
	}

	/**
	 * Consulta as configurações atuais de monitoramento.
	 *
	 * @return configurações persistidas na API
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public ConfiguracaoMonitoramentoDTO buscarConfiguracoes() throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "configuracoes", null), ConfiguracaoMonitoramentoDTO.class);
	}

	/**
	 * Atualiza a janela de indicadores padrão.
	 *
	 * @param segundos duração desejada em segundos
	 * @return duração confirmada pela API
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public int alterarJanelaIndicadoresSegundos(int segundos) throws IOException, InterruptedException {
		byte[] resposta = enviar("PUT", "configuracoes",
				Map.of("janelaIndicadoresSegundos", segundos));
		return lerJanelaIndicadoresSegundos(resposta);
	}

	/**
	 * Atualiza as configurações de monitoramento.
	 *
	 * @param configuracoes configurações desejadas
	 * @return configurações confirmadas pela API
	 * @throws IOException se a API rejeitar a requisição ou a comunicação falhar
	 * @throws InterruptedException se a thread for interrompida durante a requisição
	 */
	public ConfiguracaoMonitoramentoDTO alterarConfiguracoes(ConfiguracaoMonitoramentoDTO configuracoes)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("PUT", "configuracoes", configuracoes),
				ConfiguracaoMonitoramentoDTO.class);
	}

	private int lerJanelaIndicadoresSegundos(byte[] resposta) throws IOException {
		Map<?, ?> configuracao = objectMapper.readValue(resposta, Map.class);
		Object segundos = configuracao == null ? null : configuracao.get("janelaIndicadoresSegundos");
		return segundos == null ? JANELA_PADRAO_SEGUNDOS : Integer.parseInt(segundos.toString());
	}

	private byte[] enviar(String method, String path, Object body) throws IOException, InterruptedException {
		return enviar(method, path, body, authorizationHeader);
	}

	private byte[] enviar(String method, String path, Object body, String authorization)
			throws IOException, InterruptedException {
		HttpRequest.Builder request = HttpRequest.newBuilder(baseUri.resolve(path))
				.timeout(Duration.ofSeconds(10))
				.header("Accept", "application/json");
		if (authorization != null) {
			request.header("Authorization", authorization);
		}
		if (body == null) {
			request.method(method, HttpRequest.BodyPublishers.noBody());
		} else {
			request.header("Content-Type", "application/json")
					.method(method, HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
		}

		HttpResponse<byte[]> response = httpClient.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
		if (response.statusCode() < 200 || response.statusCode() >= 300) {
			String responseBody = mensagemErro(response.body());
			throw new IOException("API respondeu HTTP " + response.statusCode()
					+ (responseBody.isBlank() ? "" : ": " + responseBody));
		}
		return response.body();
	}

	private String criarCabecalhoAutenticacao(String codigo, String senha) {
		String credenciais = codigo + ":" + senha;
		return "Basic " + Base64.getEncoder().encodeToString(credenciais.getBytes(StandardCharsets.UTF_8));
	}

	private boolean hostLocal(String host) {
		return "localhost".equalsIgnoreCase(host)
				|| "127.0.0.1".equals(host)
				|| "::1".equals(host);
	}

	private String mensagemErro(byte[] corpo) {
		String texto = new String(corpo, java.nio.charset.StandardCharsets.UTF_8);
		try {
			JsonNode erro = objectMapper.readTree(texto);
			for (String campo : List.of("message", "detail", "error")) {
				JsonNode valor = erro.get(campo);
				if (valor != null && valor.isTextual() && !valor.asText().isBlank()) {
					return valor.asText();
				}
			}
		} catch (JsonProcessingException ignored) {
			return texto;
		}
		return texto;
	}
}
