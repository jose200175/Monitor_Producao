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

public class MonitorApiClient {

	private static final int JANELA_PADRAO_SEGUNDOS = 60;

	private final URI baseUri;
	private final HttpClient httpClient;
	private final ObjectMapper objectMapper;
	private String authorizationHeader;
	private String authenticatedCode;
	private String authenticatedPassword;
	private TrabalhadorResponseDTO authenticatedWorker;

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

	public void encerrarSessao() {
		authorizationHeader = null;
		authenticatedCode = null;
		authenticatedPassword = null;
		authenticatedWorker = null;
	}

	public boolean isAdmin() {
		return authenticatedWorker != null
				&& authenticatedWorker.perfil() == PerfilTrabalhador.ADMIN
				&& authenticatedWorker.ativo();
	}

	public String codigoTrabalhadorAtual() {
		if (authenticatedWorker == null) {
			throw new IllegalStateException("O cliente não está autenticado.");
		}
		return authenticatedWorker.codigo();
	}

	public TrabalhadorResponseDTO trabalhadorAtual() {
		return authenticatedWorker;
	}

	public List<TrabalhadorResponseDTO> listarTrabalhadores() throws IOException, InterruptedException {
		exigirAdmin();
		return objectMapper.readValue(
				enviar("GET", "trabalhadores", null),
				new TypeReference<List<TrabalhadorResponseDTO>>() {});
	}

	public TrabalhadorResponseDTO cadastrarTrabalhador(TrabalhadorRequestDTO trabalhador)
			throws IOException, InterruptedException {
		exigirAdmin();
		return objectMapper.readValue(
				enviar("POST", "trabalhadores", trabalhador), TrabalhadorResponseDTO.class);
	}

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

	public TrabalhadorResponseDTO desativarTrabalhador(Long id) throws IOException, InterruptedException {
		exigirAdmin();
		return objectMapper.readValue(
				enviar("DELETE", "trabalhadores/" + id, null), TrabalhadorResponseDTO.class);
	}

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

	public List<MaquinaResponseDTO> listarMaquinas() throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "maquinas", null),
				new TypeReference<List<MaquinaResponseDTO>>() {});
	}

	public IndicadorProducaoResponseDTO buscarIndicadores(Long maquinaId)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "maquinas/" + maquinaId + "/indicadores", null),
				IndicadorProducaoResponseDTO.class);
	}

	public IndicadorProducaoResponseDTO buscarIndicadores(Long maquinaId, int periodoSegundos)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "maquinas/" + maquinaId + "/indicadores?periodoSegundos=" + periodoSegundos, null),
				IndicadorProducaoResponseDTO.class);
	}

	public List<AlertaResponseDTO> listarAlertas() throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "alertas", null),
				new TypeReference<List<AlertaResponseDTO>>() {});
	}

	public List<LeituraResponseDTO> listarLeituras(Long maquinaId) throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "leituras/maquina/" + maquinaId, null),
				new TypeReference<List<LeituraResponseDTO>>() {});
	}

	public List<LeituraResponseDTO> listarLeituras(Long maquinaId, int periodoSegundos)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "leituras/maquina/" + maquinaId + "?periodoSegundos=" + periodoSegundos, null),
				new TypeReference<List<LeituraResponseDTO>>() {});
	}

	public MaquinaResponseDTO cadastrarMaquina(MaquinaRequestDTO maquina) throws IOException, InterruptedException {
		return objectMapper.readValue(enviar("POST", "maquinas", maquina), MaquinaResponseDTO.class);
	}

	public MaquinaResponseDTO atualizarMaquina(Long maquinaId, MaquinaRequestDTO maquina)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("PUT", "maquinas/" + maquinaId, maquina), MaquinaResponseDTO.class);
	}

	public MaquinaResponseDTO alterarIdMaquina(Long maquinaId, Long novoId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		return objectMapper.readValue(enviar("PATCH", "maquinas/" + maquinaId + "/id",
				new AlterarIdRequestDTO(novoId, codigoTrabalhador)), MaquinaResponseDTO.class);
	}

	public void excluirMaquina(Long maquinaId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		enviar("DELETE", "maquinas/" + maquinaId, new ResponsavelRequestDTO(codigoTrabalhador));
	}

	public void cadastrarLeitura(LeituraRequestDTO leitura) throws IOException, InterruptedException {
		enviar("POST", "leituras", leitura);
	}

	public LeituraResponseDTO atualizarLeitura(Long leituraId, LeituraRequestDTO leitura)
			throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("PUT", "leituras/" + leituraId, leitura), LeituraResponseDTO.class);
	}

	public LeituraResponseDTO alterarIdLeitura(Long leituraId, Long novoId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		return objectMapper.readValue(enviar("PATCH", "leituras/" + leituraId + "/id",
				new AlterarIdRequestDTO(novoId, codigoTrabalhador)), LeituraResponseDTO.class);
	}

	public void excluirLeitura(Long leituraId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		enviar("DELETE", "leituras/" + leituraId, new ResponsavelRequestDTO(codigoTrabalhador));
	}

	public List<VersaoSistemaResponseDTO> listarVersoes() throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "versoes", null),
				new TypeReference<List<VersaoSistemaResponseDTO>>() {});
	}

	public void restaurarVersao(Long versaoId, String codigoTrabalhador)
			throws IOException, InterruptedException {
		enviar("POST", "versoes/" + versaoId + "/restaurar",
				new ResponsavelRequestDTO(codigoTrabalhador));
	}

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

	public int buscarJanelaIndicadoresSegundos() throws IOException, InterruptedException {
		byte[] resposta = enviar("GET", "configuracoes", null);
		return lerJanelaIndicadoresSegundos(resposta);
	}

	public ConfiguracaoMonitoramentoDTO buscarConfiguracoes() throws IOException, InterruptedException {
		return objectMapper.readValue(
				enviar("GET", "configuracoes", null), ConfiguracaoMonitoramentoDTO.class);
	}

	public int alterarJanelaIndicadoresSegundos(int segundos) throws IOException, InterruptedException {
		byte[] resposta = enviar("PUT", "configuracoes",
				Map.of("janelaIndicadoresSegundos", segundos));
		return lerJanelaIndicadoresSegundos(resposta);
	}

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
