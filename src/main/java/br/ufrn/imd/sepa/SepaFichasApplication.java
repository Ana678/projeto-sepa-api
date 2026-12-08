package br.ufrn.imd.sepa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SepaFichasApplication {

	public static void main(String[] args) {
		SpringApplication.run(SepaFichasApplication.class, args);
	}

}
