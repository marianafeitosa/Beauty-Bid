package com.leilao.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;

import org.springframework.core.Ordered;

import org.springframework.http.HttpCookie;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import org.springframework.stereotype.Component;

import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;

@Component
public class AuthFilter implements GlobalFilter, Ordered {

    @Value("${jwt.secret}")
    private String secret;

    @Override
    public Mono<Void> filter(
            ServerWebExchange exchange,
            GatewayFilterChain chain
    ) {

        String path = exchange
                .getRequest()
                .getURI()
                .getPath();

        HttpMethod method = exchange
                .getRequest()
                .getMethod();

        /*
         * IMPORTANTE PARA CORS:
         *
         * O navegador envia uma requisição OPTIONS
         * antes de POST/PUT/DELETE.
         *
         * Essa requisição não deve exigir JWT.
         */
        if (HttpMethod.OPTIONS.equals(method)) {

            return chain.filter(exchange);
        }

        /*
         * LOGIN E CADASTRO SÃO PÚBLICOS.
         */
        if (
                "/api/auth/login".equals(path)
                ||
                "/api/auth/register".equals(path)
        ) {

            return chain.filter(
                    limparHeadersInternos(exchange)
            );
        }

        /*
         * CONSULTA DE LEILÕES É PÚBLICA.
         *
         * GET /api/leiloes
         * GET /api/leiloes/{id}
         *
         * Lances continuam protegidos.
         */
        if (
                HttpMethod.GET.equals(method)
                &&
                rotaPublicaDeLeilao(path)
        ) {

            return chain.filter(
                    limparHeadersInternos(exchange)
            );
        }

        /*
         * DAQUI PARA BAIXO:
         * usuário precisa estar autenticado.
         */
        HttpCookie cookie = exchange
                .getRequest()
                .getCookies()
                .getFirst("AUTH_TOKEN");

        if (cookie == null) {

            return negar(
                    exchange,
                    HttpStatus.UNAUTHORIZED
            );
        }

        try {

            Claims claims = validarToken(
                    cookie.getValue()
            );

            String usuarioId = claims.getSubject();

            String role = claims.get(
                    "role",
                    String.class
            );

            /*
             * VERIFICA PERMISSÃO DE ADM.
             */
            if (
                    precisaSerAdm(path, method)
                    &&
                    !"ADM".equals(role)
            ) {

                return negar(
                        exchange,
                        HttpStatus.FORBIDDEN
                );
            }

            /*
             * SEGURANÇA:
             *
             * Nunca confiamos em X-User-Id ou
             * X-User-Role enviados pelo navegador.
             *
             * Removemos os headers recebidos
             * e criamos novos usando o JWT válido.
             */
            ServerWebExchange novoExchange = exchange
                    .mutate()
                    .request(
                            exchange
                                    .getRequest()
                                    .mutate()
                                    .headers(headers -> {

                                        headers.remove(
                                                "X-User-Id"
                                        );

                                        headers.remove(
                                                "X-User-Role"
                                        );

                                        headers.add(
                                                "X-User-Id",
                                                usuarioId
                                        );

                                        headers.add(
                                                "X-User-Role",
                                                role
                                        );
                                    })
                                    .build()
                    )
                    .build();

            return chain.filter(
                    novoExchange
            );

        } catch (Exception e) {

            /*
             * JWT inválido, expirado ou adulterado.
             */
            return negar(
                    exchange,
                    HttpStatus.UNAUTHORIZED
            );
        }
    }

    /*
     * Valida assinatura e validade do JWT.
     */
    private Claims validarToken(
            String token
    ) {

        SecretKey key = Keys.hmacShaKeyFor(
                secret.getBytes(
                        StandardCharsets.UTF_8
                )
        );

        return Jwts
                .parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /*
     * GET DE LEILÕES PÚBLICO.
     *
     * Qualquer endpoint contendo /lances
     * continua protegido.
     */
    private boolean rotaPublicaDeLeilao(
            String path
    ) {

        if (!path.startsWith("/api/leiloes")) {
            return false;
        }

        return !path.contains("/lances");
    }

    /*
     * DEFINE OPERAÇÕES EXCLUSIVAS DO ADM.
     */
    private boolean precisaSerAdm(
            String path,
            HttpMethod method
    ) {

        /*
         * RELATÓRIOS.
         */
        if (path.startsWith("/api/relatorios")) {
            return true;
        }

        /*
         * CRUD ADMINISTRATIVO DE USUÁRIOS.
         */
        if (path.startsWith("/api/auth/usuarios")) {
            return true;
        }

        /*
         * CRIAR, EDITAR OU EXCLUIR LEILÃO.
         *
         * POST /lances NÃO entra nessa regra.
         */
        if (
                path.startsWith("/api/leiloes")
                &&
                !path.contains("/lances")
        ) {

            return HttpMethod.POST.equals(method)
                    ||
                    HttpMethod.PUT.equals(method)
                    ||
                    HttpMethod.DELETE.equals(method);
        }

        return false;
    }

    /*
     * REMOVE HEADERS DE IDENTIDADE
     * ENVIADOS PELO CLIENTE.
     */
    private ServerWebExchange limparHeadersInternos(
            ServerWebExchange exchange
    ) {

        return exchange
                .mutate()
                .request(
                        exchange
                                .getRequest()
                                .mutate()
                                .headers(headers -> {

                                    headers.remove(
                                            "X-User-Id"
                                    );

                                    headers.remove(
                                            "X-User-Role"
                                    );
                                })
                                .build()
                )
                .build();
    }

    /*
     * RETORNA 401 OU 403.
     */
    private Mono<Void> negar(
            ServerWebExchange exchange,
            HttpStatus status
    ) {

        exchange
                .getResponse()
                .setStatusCode(status);

        return exchange
                .getResponse()
                .setComplete();
    }

    /*
     * FAZ O FILTRO RODAR CEDO.
     */
    @Override
    public int getOrder() {
        return -1;
    }
}