package com.leilao.transacao.client;

import com.leilao.transacao.dto.ResultadoProcessamentoDTO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Component
public class VendasClient {

    private final RestClient http;

    private final String internalSecret;

    public VendasClient(
            @Value("${vendas.url}")
            String vendasUrl,

            @Value("${internal.secret}")
            String internalSecret
    ) {

        this.http =
                RestClient.builder()
                        .baseUrl(vendasUrl)
                        .build();

        this.internalSecret =
                internalSecret;
    }

    /*
     * Retry da comunicação entre microsserviços.
     *
     * Caso o vendas-service esteja temporariamente
     * indisponível ou responda com erro 5xx,
     * fazemos até 3 tentativas.
     */
    @Retryable(
            retryFor = {
                    ResourceAccessException.class,
                    HttpServerErrorException.class
            },
            maxAttempts = 3,
            backoff = @Backoff(
                    delay = 1000,
                    multiplier = 2
            )
    )
    public ResultadoProcessamentoDTO processar(
            String lanceId
    ) {

        return http
                .post()

                .uri(
                        "/internal/lances/{id}/processar",
                        lanceId
                )

                .header(
                        "X-Internal-Token",
                        internalSecret
                )

                .retrieve()

                .body(
                        ResultadoProcessamentoDTO.class
                );
    }
}