package com.industria.monitor;

import java.io.IOException;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.industria.monitor.config.LocalEnvironment;

/**
 * Inicializa a API e habilita auditoria JPA e tarefas agendadas.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@EnableJpaAuditing
@EnableScheduling
@SpringBootApplication
public class MonitorProducaoApplication {

	/**
	 * Carrega as variáveis locais e inicia a aplicação Spring Boot.
	 *
	 * @param args argumentos de inicialização
	 * @throws IOException se não for possível carregar o arquivo local de ambiente
	 */
	public static void main(String[] args) throws IOException {
		LocalEnvironment.applyToSystemProperties();
		SpringApplication.run(MonitorProducaoApplication.class, args);
	}

}
