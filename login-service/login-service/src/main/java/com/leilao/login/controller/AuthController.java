package com.leilao.login.controller;

import com.leilao.login.dto.CadastroDTO;
import com.leilao.login.dto.LoginDTO;
import com.leilao.login.dto.UsuarioResponse;

import com.leilao.login.model.Usuario;

import com.leilao.login.service.JwtService;
import com.leilao.login.service.UsuarioService;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UsuarioService usuarioService;
    private final JwtService jwtService;

    public AuthController(
            UsuarioService usuarioService,
            JwtService jwtService
    ) {
        this.usuarioService = usuarioService;
        this.jwtService = jwtService;
    }

    /*
     * Cadastro de cliente.
     */
    @PostMapping("/register")
    public UsuarioResponse cadastrar(
            @Valid
            @RequestBody
            CadastroDTO dto
    ) {

        return usuarioService
                .cadastrarCliente(dto);
    }

    /*
     * LOGIN
     *
     * Gera o JWT e salva em cookie HttpOnly.
     *
     * Como frontend e Gateway estão publicados
     * em URLs HTTPS diferentes no Render,
     * usamos:
     *
     * Secure = true
     * SameSite = None
     */
    @PostMapping("/login")
    public UsuarioResponse login(
            @Valid
            @RequestBody
            LoginDTO dto,
            HttpServletResponse response
    ) {

        Usuario usuario =
                usuarioService
                        .autenticar(dto);

        String token =
                jwtService
                        .gerarToken(usuario);

        ResponseCookie cookie =
                ResponseCookie
                        .from(
                                "AUTH_TOKEN",
                                token
                        )

                        .httpOnly(true)

                        /*
                         * Produção usa HTTPS.
                         */
                        .secure(true)

                        /*
                         * Permite o envio do cookie
                         * entre frontend e Gateway.
                         */
                        .sameSite("None")

                        .path("/")

                        .maxAge(
                                Duration.ofHours(2)
                        )

                        .build();

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
        );

        return UsuarioResponse.from(
                usuario
        );
    }

    /*
     * LOGOUT
     *
     * Remove o mesmo cookie criado no login.
     */
    @PostMapping("/logout")
    public void logout(
            HttpServletResponse response
    ) {

        ResponseCookie cookie =
                ResponseCookie
                        .from(
                                "AUTH_TOKEN",
                                ""
                        )

                        .httpOnly(true)

                        /*
                         * Deve usar as mesmas
                         * configurações do cookie
                         * criado no login.
                         */
                        .secure(true)

                        .sameSite("None")

                        .path("/")

                        .maxAge(0)

                        .build();

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
        );
    }

    /*
     * Retorna o usuário autenticado.
     *
     * O Gateway valida o JWT e envia
     * X-User-Id para o Login Service.
     */
    @GetMapping("/me")
    public UsuarioResponse me(
            @RequestHeader("X-User-Id")
            String usuarioId
    ) {

        return usuarioService
                .buscar(usuarioId);
    }
}