package br.com.restaurante.controllers;

import br.com.restaurante.dto.ChatRequestDTO;
import br.com.restaurante.dto.ChatRespostaDTO;
import br.com.restaurante.dto.MensagemHistoricoDTO;
import br.com.restaurante.services.AtendenteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/chat")
@Tag(name = "Chat", description = "Conversa com o atendente virtual")
public class ChatController {

    private final AtendenteService atendenteService;

    public ChatController(AtendenteService atendenteService) {
        this.atendenteService = atendenteService;
    }

    @PostMapping
    @Operation(summary = "Enviar mensagem",
            description = "O roteador escolhe o modelo (rápido ou forte); a resposta informa o modelo e as ferramentas usadas.")
    public ChatRespostaDTO conversar(@Valid @RequestBody ChatRequestDTO request) {
        return atendenteService.conversar(request.usuarioId(), request.mensagem());
    }

    @GetMapping("/{usuarioId}/historico")
    @Operation(summary = "Histórico salvo", description = "Mensagens do cliente e do atendente guardadas na memória persistente.")
    public List<MensagemHistoricoDTO> historico(@PathVariable Long usuarioId) {
        return atendenteService.historico(usuarioId);
    }
}
