package com.industria.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.industria.monitor.dto.trabalhador.TrabalhadorRequestDTO;
import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.enums.PerfilTrabalhador;
import com.industria.monitor.repository.TrabalhadorRepository;

@SpringBootTest(
		webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = {"MONITOR_ADMIN_CODE=", "MONITOR_ADMIN_PASSWORD=senha-admin-teste-123"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AutenticacaoTests {

	private static final String SENHA = "senha-segura-123";
	private static final String SENHA_ADMIN_TESTE = "senha-admin-teste-123";

	@Autowired
	private TrabalhadorRepository trabalhadorRepository;

	@Autowired
	private Environment environment;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void exigeLoginEPermiteGestaoSomenteAoAdmin() throws Exception {
		Trabalhador adminTeste = trabalhadorRepository.findByCodigo("ADMIN-TESTE").orElseThrow();
		assertEquals(PerfilTrabalhador.ADMIN, adminTeste.getPerfil());
		assertTrue(passwordEncoder.matches(SENHA_ADMIN_TESTE, adminTeste.getSenhaHash()));
		assertEquals(200, enviar(
				"GET", "/auth/me", null, basic("ADMIN-TESTE", SENHA_ADMIN_TESTE)).statusCode());
		HttpResponse<String> openApi = enviar(
				"GET", "/v3/api-docs", null, basic("ADMIN-TESTE", SENHA_ADMIN_TESTE));
		assertEquals(200, openApi.statusCode());
		assertTrue(openApi.body().contains("\"openapi\""));

		Trabalhador admin = criarTrabalhador("ADMIN-AUTH", PerfilTrabalhador.ADMIN);
		Trabalhador trabalhador = criarTrabalhador("OPERADOR-AUTH", PerfilTrabalhador.TRABALHADOR);

		assertEquals(401, enviar("GET", "/maquinas", null, null).statusCode());
		assertEquals(200, enviar("GET", "/auth/me", null, basic(trabalhador.getCodigo())).statusCode());
		assertEquals(403, enviar("GET", "/trabalhadores", null, basic(trabalhador.getCodigo())).statusCode());

		TrabalhadorRequestDTO codigoInvalido = new TrabalhadorRequestDTO(
				"COD:INVALIDO", "Código inválido", "senha-nova-segura-12",
				PerfilTrabalhador.TRABALHADOR, true);
		assertEquals(400, enviar(
				"POST", "/trabalhadores", objectMapper.writeValueAsString(codigoInvalido), basic(admin.getCodigo()))
						.statusCode());

		TrabalhadorRequestDTO novo = new TrabalhadorRequestDTO(
				"NOVO-ADMIN", "Nova administradora", "senha-nova-segura-12",
				PerfilTrabalhador.ADMIN, true);
		assertEquals(201, enviar(
				"POST", "/trabalhadores", objectMapper.writeValueAsString(novo), basic(admin.getCodigo()))
						.statusCode());

		Trabalhador novoAdmin = trabalhadorRepository.findByCodigo("NOVO-ADMIN").orElseThrow();
		assertNotEquals(novo.senha(), novoAdmin.getSenhaHash());
		assertTrue(passwordEncoder.matches(novo.senha(), novoAdmin.getSenhaHash()));
	}

	private Trabalhador criarTrabalhador(String codigo, PerfilTrabalhador perfil) {
		Trabalhador trabalhador = new Trabalhador();
		trabalhador.setCodigo(codigo);
		trabalhador.setNome(codigo);
		trabalhador.setSenhaHash(passwordEncoder.encode(SENHA));
		trabalhador.setPerfil(perfil);
		trabalhador.setAtivo(true);
		return trabalhadorRepository.saveAndFlush(trabalhador);
	}

	private String basic(String codigo) {
		return basic(codigo, SENHA);
	}

	private String basic(String codigo, String senha) {
		String credenciais = codigo + ":" + senha;
		return "Basic " + Base64.getEncoder().encodeToString(credenciais.getBytes(StandardCharsets.UTF_8));
	}

	private HttpResponse<String> enviar(String method, String path, String body, String authorization)
			throws Exception {
		int port = environment.getProperty("local.server.port", Integer.class);
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Accept", "application/json");
		if (authorization != null) {
			request.header("Authorization", authorization);
		}
		if (body == null) {
			request.method(method, HttpRequest.BodyPublishers.noBody());
		} else {
			request.header("Content-Type", "application/json")
					.method(method, HttpRequest.BodyPublishers.ofString(body));
		}
		return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
	}
}
