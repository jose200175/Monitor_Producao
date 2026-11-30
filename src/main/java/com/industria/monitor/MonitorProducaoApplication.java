package com.industria.monitor;

import java.io.IOException;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.industria.monitor.config.LocalEnvironment;

@EnableJpaAuditing 
@EnableScheduling
@SpringBootApplication
public class MonitorProducaoApplication {

	public static void main(String[] args) throws IOException {
		LocalEnvironment.applyToSystemProperties();
		SpringApplication.run(MonitorProducaoApplication.class, args);
	}

}
