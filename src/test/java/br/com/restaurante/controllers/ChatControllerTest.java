package br.com.restaurante.controllers;

import br.com.restaurante.dto.ChatRespostaDTO;
import br.com.restaurante.dto.MensagemHistoricoDTO;
import br.com.restaurante.services.AtendenteService;
import br.com.restaurante.services.HistoricoService;
import br.com.restaurante.services.UsuarioNaoEncontradoException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    AtendenteService atendenteService;
    @MockitoBean
    HistoricoService historicoService;

    @Test
    void devolveRespostaModeloEFerramentas() throws Exception {
        when(atendenteService.conversar(1L, "Qual o cardápio?"))
                .thenReturn(new ChatRespostaDTO("Temos moqueca...", "rapido", List.of("verCardapio")));

        mvc.perform(post("/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\": 1, \"mensagem\": \"Qual o cardápio?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resposta").value("Temos moqueca..."))
                .andExpect(jsonPath("$.modelo").value("rapido"))
                .andExpect(jsonPath("$.ferramentas[0]").value("verCardapio"));
    }

    @Test
    void validaCamposObrigatorios() throws Exception {
        mvc.perform(post("/chat").contentType(MediaType.APPLICATION_JSON).content("{\"mensagem\": \"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalhes.length()").value(2));
        verifyNoInteractions(atendenteService);
    }

    @Test
    void jsonInvalidoDa400() throws Exception {
        mvc.perform(post("/chat").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void usuarioInexistenteDa404() throws Exception {
        when(atendenteService.conversar(eq(99L), any())).thenThrow(new UsuarioNaoEncontradoException(99L));

        mvc.perform(post("/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\": 99, \"mensagem\": \"oi\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void falhaDoProvedorDeModelosDa503SemVazarDetalhes() throws Exception {
        when(atendenteService.conversar(anyLong(), any()))
                .thenThrow(new RuntimeException("Connection refused: localhost:11434"));

        mvc.perform(post("/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\": 1, \"mensagem\": \"oi\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("indisponível")));
    }

    @Test
    void devolveHistorico() throws Exception {
        when(historicoService.historico(1L)).thenReturn(List.of(
                new MensagemHistoricoDTO("cliente", "oi"), new MensagemHistoricoDTO("atendente", "Olá!")));

        mvc.perform(get("/chat/1/historico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].autor").value("atendente"));
    }
}
