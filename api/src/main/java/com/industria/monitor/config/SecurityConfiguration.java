package com.industria.monitor.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

import com.industria.monitor.repository.TrabalhadorRepository;

@Configuration
public class SecurityConfiguration {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	UserDetailsService userDetailsService(TrabalhadorRepository repository) {
		return codigo -> repository.findByCodigo(codigo)
				.filter(trabalhador -> trabalhador.isAtivo()
						&& trabalhador.getSenhaHash() != null
						&& !trabalhador.getSenhaHash().isBlank())
				.map(trabalhador -> User.withUsername(trabalhador.getCodigo())
						.password(trabalhador.getSenhaHash())
						.roles(trabalhador.getPerfil().name())
						.build())
				.orElseThrow(() -> new UsernameNotFoundException("Credenciais inválidas"));
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		AuthenticationEntryPoint entryPoint = (request, response, exception) -> {
			response.setStatus(401);
			response.setContentType("application/json");
			response.setCharacterEncoding("UTF-8");
			response.setHeader("WWW-Authenticate", "Basic realm=\"Monitor de Produção\", charset=\"UTF-8\"");
			response.getWriter().write("{\"message\":\"Código ou senha inválidos; autentique-se para continuar.\"}");
		};
		return http
				.csrf(AbstractHttpConfigurer::disable)
				.sessionManagement(session ->
						session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
						.requestMatchers("/trabalhadores/**").hasRole("ADMIN")
						.anyRequest().authenticated())
				.httpBasic(basic -> basic.authenticationEntryPoint(entryPoint))
				.build();
	}
}
