package br.com.restaurante.services;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.store.memory.chat.InMemoryChatMemoryStore;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MemoriaPorTurnosTest {

    private static final SystemMessage SISTEMA = SystemMessage.from("Você é um atendente.");

    /** Um turno com ferramenta: pergunta, chamada, resultado, resposta (4 mensagens). */
    private static List<ChatMessage> turnoComFerramenta(int n) {
        ToolExecutionRequest chamada = ToolExecutionRequest.builder().id("t" + n).name("verCardapio").arguments("{}").build();
        return List.of(
                UserMessage.from("pergunta " + n),
                AiMessage.from(chamada),
                ToolExecutionResultMessage.from(chamada, "cardápio " + n),
                AiMessage.from("resposta " + n));
    }

    @Test
    void historicoSempreComecaNumaMensagemDoClienteDepoisDoSistema() {
        MemoriaPorTurnos memoria = new MemoriaPorTurnos(1L, 10, new InMemoryChatMemoryStore());
        memoria.add(SISTEMA);
        for (int i = 1; i <= 6; i++) {
            turnoComFerramenta(i).forEach(memoria::add);
        }

        List<ChatMessage> mensagens = memoria.messages();

        assertThat(mensagens.size()).isLessThanOrEqualTo(10);
        assertThat(mensagens.getFirst()).isEqualTo(SISTEMA);
        assertThat(mensagens.get(1)).isInstanceOf(UserMessage.class);
        assertThat(mensagens.getLast()).isEqualTo(AiMessage.from("resposta 6"));
        // Turnos cortados inteiros: sobram os dois últimos (2 x 4 mensagens + sistema).
        assertThat(mensagens).hasSize(9).contains(UserMessage.from("pergunta 5"));
    }

    @Test
    void turnoAtualNuncaECortadoMesmoMaiorQueAJanela() {
        MemoriaPorTurnos memoria = new MemoriaPorTurnos(1L, 4, new InMemoryChatMemoryStore());
        memoria.add(SISTEMA);
        memoria.add(UserMessage.from("pedido longo"));
        for (int i = 0; i < 5; i++) {
            ToolExecutionRequest chamada = ToolExecutionRequest.builder().id("x" + i).name("buscarCep").arguments("{}").build();
            memoria.add(AiMessage.from(chamada));
            memoria.add(ToolExecutionResultMessage.from(chamada, "ok"));
        }

        List<ChatMessage> mensagens = memoria.messages();

        assertThat(mensagens.get(1)).isEqualTo(UserMessage.from("pedido longo"));
        assertThat(mensagens).hasSize(12);
    }

    @Test
    void corrigeHistoricoAntigoQueComecaNoMeioDeUmTurno() {
        InMemoryChatMemoryStore store = new InMemoryChatMemoryStore();
        List<ChatMessage> quebrado = new ArrayList<>(turnoComFerramenta(1));
        quebrado.removeFirst(); // começa na chamada de ferramenta, sem a pergunta
        quebrado.addFirst(SISTEMA);
        quebrado.addAll(turnoComFerramenta(2));
        store.updateMessages(1L, quebrado);

        List<ChatMessage> mensagens = new MemoriaPorTurnos(1L, 20, store).messages();

        assertThat(mensagens.getFirst()).isEqualTo(SISTEMA);
        assertThat(mensagens.get(1)).isEqualTo(UserMessage.from("pergunta 2"));
    }

    @Test
    void mensagemDeSistemaNovaSubstituiAAntiga() {
        MemoriaPorTurnos memoria = new MemoriaPorTurnos(1L, 20, new InMemoryChatMemoryStore());
        memoria.add(SISTEMA);
        memoria.add(UserMessage.from("oi"));
        memoria.add(SystemMessage.from("Cliente: Ana"));

        assertThat(memoria.messages()).containsExactly(SystemMessage.from("Cliente: Ana"), UserMessage.from("oi"));
    }
}
