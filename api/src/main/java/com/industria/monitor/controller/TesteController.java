package com.industria.monitor.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fornece um endpoint simples de verificação da disponibilidade da API.
 *
 * @author Eduarda Santana Santos
 * @author Jhony Menezes Reis
 * @author João Pedro Rodrigues de Azevedo​
 * @author Jonas Francisco Nascimento Bomfim​
 * @author José Santos do Nascimento Neto
 * @author Thirzá Larissa Azevedo de Menezes Granja
 */
@RestController
public class TesteController {

    /**
     * Retorna uma mensagem para confirmar que a API está respondendo.
     *
     * @return mensagem de disponibilidade
     */
    @GetMapping("/")
    public String inicio() {
        return "Monitor de Producao - API funcionando!";
    }
}