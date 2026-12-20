package br.com.restaurante.controllers;

import br.com.restaurante.dto.UsuarioRequestDTO;
import br.com.restaurante.dto.UsuarioResponseDTO;
import br.com.restaurante.services.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/usuarios")
@Tag(name = "Usuários", description = "Identificação do cliente pelo telefone")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping
    @Operation(summary = "Entrar no atendimento",
            description = "Cria o usuário ou, se o telefone já existir, retorna o usuário existente (e o histórico dele continua).")
    public UsuarioResponseDTO entrar(@Valid @RequestBody UsuarioRequestDTO request) {
        return UsuarioResponseDTO.de(usuarioService.entrar(request.nome(), request.telefone()));
    }
}
