package com.industria.monitor.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.industria.monitor.model.Trabalhador;
import com.industria.monitor.model.enums.PerfilTrabalhador;
import com.industria.monitor.repository.TrabalhadorRepository;

@Configuration
public class TrabalhadorAdminBootstrap {

	private static final Logger LOGGER = LoggerFactory.getLogger(TrabalhadorAdminBootstrap.class);
	private static final int SENHA_MINIMA = 12;

	@Bean
	ApplicationRunner configurarAdministradorInicial(
			Environment environment,
			TrabalhadorRepository repository,
			PasswordEncoder passwordEncoder) {
		return args -> {
			String codigo = environment.getProperty("MONITOR_ADMIN_CODE");
			String senha = environment.getProperty("MONITOR_ADMIN_PASSWORD");
			String nome = environment.getProperty("MONITOR_ADMIN_NAME", "Administrador inicial");
			if (repository.countByPerfilAndAtivoTrue(PerfilTrabalhador.ADMIN) > 0) {
				return;
			}
			boolean dev = environment.acceptsProfiles(Profiles.of("dev"));
			if ((codigo == null || codigo.isBlank()) && (senha == null || senha.isBlank())) {
				LOGGER.warn("Nenhum administrador ativo foi encontrado. Configure MONITOR_ADMIN_CODE e "
						+ "MONITOR_ADMIN_PASSWORD para criar o primeiro acesso administrativo.");
				return;
			}
			if ((codigo == null || codigo.isBlank()) && dev) {
				codigo = "ADMIN-TESTE";
			}
			if (codigo == null || codigo.isBlank() || senha == null || senha.isBlank()) {
				throw new IllegalStateException(
						"Defina MONITOR_ADMIN_CODE e MONITOR_ADMIN_PASSWORD para configurar o administrador inicial.");
			}
			if (codigo.trim().length() > 40 || codigo.contains(":")) {
				throw new IllegalStateException(
						"MONITOR_ADMIN_CODE deve ter até 40 caracteres e não pode conter dois-pontos.");
			}
			if (senha.length() < SENHA_MINIMA) {
				throw new IllegalStateException(
						"MONITOR_ADMIN_PASSWORD deve conter pelo menos " + SENHA_MINIMA + " caracteres.");
			}

			Trabalhador admin = repository.findByCodigo(codigo.trim()).orElseGet(Trabalhador::new);
			admin.setCodigo(codigo.trim());
			admin.setNome(nome == null || nome.isBlank() ? "Administrador inicial" : nome.trim());
			admin.setSenhaHash(passwordEncoder.encode(senha));
			admin.setPerfil(PerfilTrabalhador.ADMIN);
			admin.setAtivo(true);
			repository.save(admin);
		};
	}
}
