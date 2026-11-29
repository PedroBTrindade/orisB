package com.oris;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class OrisApplication {

	public static void main(String[] args) {
		// Os servidores (ex.: Render) rodam em UTC. Fixamos o fuso do Brasil para que
		// "emoções de hoje", dia da semana e "último acesso" batam com o horário do usuário.
		TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
		SpringApplication.run(OrisApplication.class, args);
	}

}
