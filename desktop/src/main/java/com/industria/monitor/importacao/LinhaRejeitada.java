package com.industria.monitor.importacao;

/**
 * Registra um registro CSV que não foi importado e a razão da rejeição.
 *
 * @param numeroLinha número do registro no arquivo; zero identifica falha posterior na API
 * @param conteudo conteúdo original reconstruído do registro
 * @param motivo explicação legível da rejeição
  
 */
public record LinhaRejeitada(int numeroLinha, String conteudo, String motivo) {
}
