package br.com.restaurante.controllers;

import br.com.restaurante.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Sobe a aplicação inteira (sem chamar o LLM) e confere as rotas que não dependem do modelo. */
@SpringBootTest
@AutoConfigureMockMvc
class AplicacaoIntegracaoTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    UsuarioRepository usuarioRepository;

    @Test
    void mesmoTelefoneRetornaOMesmoUsuario() throws Exception {
        String json = mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Carla\", \"telefone\": \"(71) 98888-0001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telefone").value("71988880001"))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Carla S.\", \"telefone\": \"71988880001\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(com.jayway.jsonpath.JsonPath.<Integer>read(json, "$.id")))
                .andExpect(jsonPath("$.nome").value("Carla")); // mantém o cadastro original
    }

    @Test
    void usuarioInvalidoDa400() throws Exception {
        mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"\", \"telefone\": \"abc\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void historicoDeUsuarioNovoEhVazioEDeInexistenteDa404() throws Exception {
        Long id = usuarioRepository.findByTelefone("71988880002")
                .orElseGet(() -> usuarioRepository.save(new br.com.restaurante.entities.Usuario("Davi", "71988880002")))
                .getId();

        mvc.perform(get("/chat/" + id + "/historico")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/chat/999999/historico")).andExpect(status().isNotFound());
    }

    @Test
    void swaggerDocumentaAsRotas() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Atendente Virtual de Restaurante"))
                .andExpect(jsonPath("$.paths['/chat']").exists())
                .andExpect(jsonPath("$.paths['/usuarios']").exists());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void paginaDoChatEhServida() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Atendente virtual")));
    }
}
