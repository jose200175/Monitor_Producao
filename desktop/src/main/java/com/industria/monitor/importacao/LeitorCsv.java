package com.industria.monitor.importacao;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PushbackReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Localiza, valida e interpreta arquivos CSV em UTF-8.
 *
  
 */
public final class LeitorCsv {

	private LeitorCsv() {
	}

	/**
	 * Normaliza o caminho e verifica a extensão, a existência e a legibilidade do arquivo.
	 *
	 * @param arquivo caminho informado pelo usuário
	 * @return caminho absoluto e normalizado do arquivo validado
	 * @throws IOException se ocorrer uma falha ao consultar o arquivo
	 * @throws IllegalArgumentException se o caminho não apontar para um CSV legível
	 */
	public static Path localizarEVerificar(Path arquivo) throws IOException {
		if (arquivo == null) {
			throw new IllegalArgumentException("Informe o caminho do arquivo CSV.");
		}
		Path absoluto = arquivo.toAbsolutePath().normalize();
		if (!absoluto.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv")) {
			throw new IllegalArgumentException("O arquivo deve possuir extensão .csv.");
		}
		if (!Files.exists(absoluto)) {
			throw new IllegalArgumentException("Arquivo CSV não encontrado: " + absoluto);
		}
		if (!Files.isRegularFile(absoluto)) {
			throw new IllegalArgumentException("O caminho informado não é um arquivo CSV.");
		}
		if (!Files.isReadable(absoluto)) {
			throw new IllegalArgumentException("O arquivo CSV não pode ser lido.");
		}
		return absoluto;
	}

	/**
	 * Lê todos os registros do CSV. Para processar arquivos grandes, prefira {@link #percorrer(Path, Consumer)}.
	 *
	 * @param arquivo arquivo CSV de origem
	 * @return registros em ordem, com um campo por coluna
	 * @throws IOException se o arquivo não puder ser lido
	 * @throws IllegalArgumentException se o caminho ou o conteúdo CSV forem inválidos
	 */
	public static List<List<String>> ler(Path arquivo) throws IOException {
		List<List<String>> registros = new ArrayList<>();
		percorrer(arquivo, registros::add);
		return List.copyOf(registros);
	}

	/**
	 * Processa cada registro conforme é lido, sem manter o conteúdo integral do arquivo em memória.
	 *
	 * @param arquivo arquivo CSV de origem
	 * @param aoLerRegistro ação executada para cada registro já dividido em campos
	 * @throws IOException se o arquivo não puder ser lido
	 * @throws IllegalArgumentException se o caminho, o consumidor ou o conteúdo CSV forem inválidos
	 */
	public static void percorrer(Path arquivo, Consumer<List<String>> aoLerRegistro) throws IOException {
		if (aoLerRegistro == null) {
			throw new IllegalArgumentException("Informe o processamento de cada registro CSV.");
		}
		Path verificado = localizarEVerificar(arquivo);
		try (BufferedReader leitor = Files.newBufferedReader(verificado, StandardCharsets.UTF_8)) {
			interpretarCsv(leitor, aoLerRegistro);
		}
	}

	/**
	 * Cria um mapa de nomes de coluna normalizados para os índices correspondentes.
	 *
	 * @param cabecalho nomes das colunas lidos do primeiro registro
	 * @return índices das colunas em ordem de inserção
	 * @throws IllegalArgumentException se houver coluna vazia, repetida ou cabeçalho vazio
	 */
	public static Map<String, Integer> criarIndices(List<String> cabecalho) {
		Map<String, Integer> indices = new LinkedHashMap<>();
		for (int i = 0; i < cabecalho.size(); i++) {
			String nome = cabecalho.get(i).trim().toLowerCase(Locale.ROOT);
			if (nome.isBlank()) {
				throw new IllegalArgumentException("Cabeçalho contém uma coluna sem nome.");
			}
			if (indices.putIfAbsent(nome, i) != null) {
				throw new IllegalArgumentException("Cabeçalho contém a coluna duplicada: " + nome);
			}
		}
		if (indices.isEmpty()) {
			throw new IllegalArgumentException("Cabeçalho do CSV está vazio.");
		}
		return indices;
	}

	static List<List<String>> interpretarCsv(String texto) {
		List<List<String>> registros = new ArrayList<>();
		try {
			interpretarCsv(new java.io.StringReader(texto), registros::add);
		} catch (IOException exception) {
			throw new IllegalStateException("Não foi possível interpretar o conteúdo CSV.", exception);
		}
		return registros;
	}

	private static void interpretarCsv(
			java.io.Reader origem,
			Consumer<List<String>> aoLerRegistro) throws IOException {
		PushbackReader leitor = new PushbackReader(origem, 1);
		List<String> registro = new ArrayList<>();
		StringBuilder campo = new StringBuilder();
		boolean entreAspas = false;
		boolean primeiroCaractere = true;

		int codigo;
		while ((codigo = leitor.read()) != -1) {
			char atual = (char) codigo;
			if (primeiroCaractere) {
				primeiroCaractere = false;
				if (atual == '\uFEFF') {
					continue;
				}
			}
			if (atual == '"') {
				if (entreAspas) {
					int proximo = leitor.read();
					if (proximo == '"') {
						campo.append('"');
					} else {
						entreAspas = false;
						if (proximo != -1) {
							leitor.unread(proximo);
						}
					}
				} else {
					entreAspas = true;
				}
			} else if (atual == ',' && !entreAspas) {
				registro.add(campo.toString());
				campo.setLength(0);
			} else if ((atual == '\n' || atual == '\r') && !entreAspas) {
				if (atual == '\r') {
					int proximo = leitor.read();
					if (proximo != '\n' && proximo != -1) {
						leitor.unread(proximo);
					}
				}
				registro.add(campo.toString());
				campo.setLength(0);
				aoLerRegistro.accept(List.copyOf(registro));
				registro = new ArrayList<>();
			} else {
				campo.append(atual);
			}
		}

		if (entreAspas) {
			throw new IllegalArgumentException("CSV inválido: aspas não fechadas.");
		}
		if (!registro.isEmpty() || campo.length() > 0) {
			registro.add(campo.toString());
			aoLerRegistro.accept(List.copyOf(registro));
		}
	}
}
