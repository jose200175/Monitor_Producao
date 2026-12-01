package com.industria.monitor.controller;

import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Converte exceções conhecidas em respostas HTTP com mensagens uniformes.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	/**
	 * Converte uma exceção com status definido em resposta da API.
	 *
	 * @param exception exceção contendo o status e a mensagem
	 * @return resposta com status e erro correspondente
	 */
	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<ApiError> handleResponseStatus(ResponseStatusException exception) {
		String message = exception.getReason() == null
				? exception.getStatusCode().toString()
				: exception.getReason();
		return ResponseEntity.status(exception.getStatusCode()).body(new ApiError(message));
	}

	/**
	 * Consolida erros de validação dos campos da requisição.
	 *
	 * @param exception exceção produzida pela validação dos argumentos
	 * @return resposta HTTP 400 com as mensagens de validação
	 */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
		String message = exception.getBindingResult().getFieldErrors().stream()
				.map(error -> error.getDefaultMessage())
				.distinct()
				.collect(Collectors.joining("; "));
		if (message.isBlank()) {
			message = "Os dados informados são inválidos.";
		}
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(message));
	}

	/**
	 * Trata corpos ausentes ou incompatíveis com o formato esperado.
	 *
	 * @param exception exceção de leitura do corpo HTTP
	 * @return resposta HTTP 400 com mensagem de formato
	 */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiError> handleCorpoInvalido(HttpMessageNotReadableException exception) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(new ApiError("O corpo da requisição está ausente ou é inválido."));
	}

	/**
	 * Trata parâmetros de rota ou consulta com tipo incompatível.
	 *
	 * @param exception exceção que identifica o parâmetro inválido
	 * @return resposta HTTP 400 com o nome do parâmetro
	 */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ApiError> handleTipoInvalido(MethodArgumentTypeMismatchException exception) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(new ApiError("Valor inválido para o parâmetro '" + exception.getName() + "'."));
	}

	/**
	 * Converte argumentos inválidos em uma mensagem de erro da API.
	 *
	 * @param exception exceção com a causa da validação
	 * @return resposta HTTP 400
	 */
	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ApiError> handleArgumentoInvalido(IllegalArgumentException exception) {
		String message = exception.getMessage() == null || exception.getMessage().isBlank()
				? "Os dados informados são inválidos."
				: exception.getMessage();
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(message));
	}

	/**
	 * Corpo padrão das respostas de erro da API.
	 *
	 * @param message mensagem legível do erro
	 */
	public record ApiError(String message) {
	}
}
