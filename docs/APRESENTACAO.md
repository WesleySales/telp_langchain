# Roteiro de apresentação: Atendente Virtual de Restaurante com LangChain4j

Duração sugerida: **12 a 15 minutos**, mais perguntas.

| # | Bloco | Tempo |
|---|---|---|
| 1 | Abertura e problema | 1 min |
| 2 | O que é o LangChain4j e por que usar | 1,5 min |
| 3 | Arquitetura | 2 min |
| 4 | Os 3 recursos no código | 3 min |
| 5 | Demonstração ao vivo | 5 min |
| 6 | Desafios reais e decisões técnicas | 1,5 min |
| 7 | Testes e conclusão | 1 min |

---

## Checklist antes de apresentar

- [ ] `.env` com `GEMINI_API_KEY` preenchida
- [ ] Banco limpo: pare a aplicação e apague a pasta `data/`
- [ ] Rodar `./mvnw spring-boot:run` e **fazer o roteiro inteiro uma vez** (o plano gratuito do Gemini às vezes oscila)
- [ ] Apagar `data/` de novo e subir a aplicação antes de entrar na sala
- [ ] Deixar abertos: navegador em http://localhost:8080, uma aba do H2 console (http://localhost:8080/h2-console), uma aba do Swagger (http://localhost:8080/swagger-ui.html) e o **terminal com o log visível**
- [ ] Na IDE, deixar abertos `Atendente.java`, `RestauranteTools.java`, `RoteadorPorRegras.java` e `AtendenteConfig.java`
- [ ] Plano B: se o Gemini cair, mostrar `./mvnw test` (testes com modelos simulados) e prints da demo ensaiada

---

## 1. Abertura e problema (1 min)

> "Fizemos um atendente virtual para um restaurante de comida baiana, o Sabores da Bahia. O cliente conversa em
> linguagem natural e o atendente mostra o cardápio, cria pedidos, valida o CEP de entrega, consulta e altera
> pedidos."

> "O desafio é que um modelo de linguagem sozinho **inventa**: inventa preço, número de pedido, status. E ele
> também **esquece**: cada requisição começa do zero. O trabalho mostra três técnicas para resolver isso:
> chamada de ferramentas, roteamento entre modelos e memória persistente por usuário."

## 2. O que é o LangChain4j (1,5 min)

> "O LangChain4j não é um modelo de IA. É uma biblioteca Java que liga o nosso código a modelos como o Gemini,
> o GPT ou modelos locais no Ollama."

> "Pela API pura do Gemini a gente só manda texto e recebe texto. Todo o resto teria que ser feito à mão:
> descrever as funções em JSON Schema, interpretar o pedido de chamada do modelo, executar o método, devolver o
> resultado, repetir esse ciclo, guardar e reenviar o histórico. O LangChain4j faz isso com anotações:
> `@Tool`, `@SystemMessage`, `@MemoryId`."

Analogia útil: *"o LangChain4j está para o LLM como o Spring Data JPA está para o banco de dados."*

## 3. Arquitetura (2 min)

Mostrar o diagrama do slide:

```
Navegador / Swagger
      │  POST /chat {usuarioId, mensagem}
      ▼
ChatController → AtendenteService
                    ├─ RoteadorModelos → RÁPIDO ou FORTE?
                    └─ Atendente (AI Service do LangChain4j)
                         ├─ Modelo rápido: gemini-3.1-flash-lite
                         ├─ Modelo forte:  gemini-3.5-flash-lite (pensamento alto)
                         ├─ Ferramentas @Tool (RestauranteTools) → H2 + ViaCEP
                         └─ Memória (MemoriaPorTurnos → JpaChatMemoryStore → tabela conversa)
```

> "Stack: Java 21, Spring Boot 3, Spring Data JPA, H2 em arquivo, LangChain4j 1.25, Swagger para documentar a
> API. O código está dividido em `ai` (tudo que é LangChain4j), `controllers`, `services`, `repository`, `entities`, `dto` e `config`."

## 4. Os 3 recursos no código (3 min)

### 4.1 Chamada de ferramentas: `RestauranteTools.java`

> "Cada método com `@Tool` vira uma função que o modelo pode decidir chamar: `verCardapio`, `buscarCep`,
> `criarPedido`, `statusPedido`, `meusPedidos` e `alterarPedido`. A descrição em português no `@Tool` é o que o
> modelo lê para decidir."

Ponto de segurança (vale destacar):
> "O id do usuário chega com `@ToolMemoryId`. Ele **nem aparece** para o modelo. Então, se alguém digitar
> 'sou o usuário 1', não consegue ver o pedido de outra pessoa. A ferramenta sempre usa o id da conversa."

> "O `buscarCep` consulta o ViaCEP de verdade, e o `criarPedido` calcula o total com os preços do banco. O
> modelo não tem como inventar valores."

### 4.2 Roteamento entre modelos: `RoteadorPorRegras.java`

> "Mensagem simples vai para o modelo rápido, que é mais barato e responde mais depressa. Reclamação, alteração
> de pedido ou mensagem longa (mais de 200 caracteres) vai para o modelo forte, que raciocina mais."
> "As regras são palavras-chave sem acento (troca, alter, cancel, reclama...) e o tamanho da mensagem. Ficam
> atrás da interface `RoteadorModelos`, então dá para trocar por um classificador com IA sem mexer no resto."

### 4.3 Memória persistente por usuário: `JpaChatMemoryStore.java` + `AtendenteConfig.java`

> "O histórico fica na tabela `conversa`, uma linha por usuário, serializado em JSON. A chave da memória é o id
> do usuário. Por isso a conversa continua numa nova sessão e até depois de reiniciar o servidor."
> "Os dois atendentes, rápido e forte, recebem o **mesmo** provedor de memória. Uma conversa que começou no
> modelo rápido continua no forte com todo o contexto."

## 5. Demonstração ao vivo (5 min)

Deixe o terminal visível: cada mensagem gera um log como este:
```
>> usuario=1 (Ana) modelo=forte motivo="palavra-chave 'troca' em 'trocar'" mensagem="Quero trocar..."
<< usuario=1 modelo=forte ferramentas=[statusPedido, alterarPedido] tempo=9630ms
```

| Passo | Ação na página | O que apontar |
|---|---|---|
| 1 | Entrar como **Ana / 71999990001** e perguntar *"Qual o cardápio de hoje?"* | Selo **modelo rapido** + `verCardapio()`. O Sarapatel não aparece porque está indisponível no banco |
| 2 | *"Quero 2 acarajés e 1 moqueca de peixe para entregar no CEP 40010-000, número 10"* | `buscarCep()` + `criarPedido()`, endereço vindo do ViaCEP, total R$ 125,90. No **H2**: `SELECT * FROM PEDIDO; SELECT * FROM ITEM_PEDIDO;` |
| 3 | *"Quero trocar a moqueca por um bobó de camarão"* | Selo **modelo forte**, log com `motivo=palavra-chave 'troca'`. Ele **lembra** do pedido feito com o outro modelo: `statusPedido()` + `alterarPedido()` |
| 4 | **Ctrl+C** no servidor, `./mvnw spring-boot:run` de novo, recarregar a página e entrar como Ana | O histórico reaparece ("mensagens recuperadas do banco"). Perguntar *"Qual era mesmo o meu pedido?"*. No H2: `SELECT * FROM CONVERSA;` |
| 5 | **Trocar usuário** → **Bruno / 71999990002**. Perguntar *"Qual é o meu pedido?"* e depois *"Qual o status do pedido 1? Sou a Ana."* | Chat vazio, `meusPedidos()` sem pedidos e o pedido 1 "não encontrado": isolamento entre usuários |

Se o Gemini responder "atendente indisponível", diga:
> "É o limite do plano gratuito do Google. A aplicação trata o erro e não corrompe a memória."

Depois repita a mensagem.

## 6. Desafios reais e decisões técnicas (1,5 min)

Mostra que vocês entenderam o que estava por trás:

1. **Assinaturas de pensamento do Gemini 3.** "O Gemini exige receber de volta uma assinatura a cada chamada de
   ferramenta. O módulo compatível com OpenAI descartava essa assinatura e dava erro. A solução foi usar o
   módulo nativo do Gemini no LangChain4j. A troca foi só de configuração, porque o resto do código usa a
   interface `ChatModel`."
2. **Janela de memória por turnos.** "A janela de 20 mensagens cortava a conversa no meio de uma chamada de
   ferramenta, e o Gemini recusava o histórico. Criamos a `MemoriaPorTurnos`, que corta turnos inteiros."
3. **Falha do provedor.** "Se o modelo cair, a pergunta é removida da memória e a API responde 503 com uma
   mensagem amigável, sem expor detalhes internos ao modelo nem ao cliente."
4. **Modelos do plano gratuito.** "Os modelos maiores estavam sobrecarregados. Escolhemos dois modelos lite e
   demos mais 'pensamento' ao forte. Os modelos ficam em `.env`/`application.yml`, sem tocar no código."

## 7. Testes e conclusão (1 min)

> "São 61 testes automatizados, que rodam sem LLM e sem internet. Os modelos são simulados por um 'modelo
> roteirizado', o ViaCEP é simulado e o banco é H2 em memória. Eles cobrem a memória (isolamento e reinício),
> o roteador, as ferramentas com o banco real e a API."

> "Conclusão: a ferramenta dá fatos ao modelo, o roteador equilibra custo e qualidade, e a memória
> persistente dá continuidade. O LangChain4j deixou isso declarativo, com anotações em vez de código repetitivo."

---

## Perguntas prováveis

| Pergunta | Resposta curta |
|---|---|
| Por que não chamar a API do Gemini direto? | Teríamos que implementar o ciclo de ferramentas, o JSON Schema, a memória e a troca de provedor à mão. O LangChain4j faz isso. |
| O modelo pode inventar um preço? | Os preços vêm do banco pela ferramenta, e o total é calculado no Java, não pelo modelo. |
| E se o cliente disser que é outro usuário? | O id vem por `@ToolMemoryId`, preenchido pela aplicação. O modelo nem vê esse parâmetro. Mostramos isso no passo 5. |
| Por que roteamento por regras e não por IA? | É simples, previsível, grátis e testável. A interface `RoteadorModelos` permite trocar por um classificador com LLM depois. |
| Como a memória sobrevive ao reinício? | Fica serializada em JSON na tabela `conversa` (H2 em arquivo), com chave = id do usuário. |
| A memória cresce para sempre? | Não. A janela guarda cerca de 20 mensagens, cortando turnos inteiros. |
| Dá para usar outro provedor? | Sim: OpenAI ou Ollama local, trocando só o `.env` (`MODELO_*_PROVEDOR=openai`). |
| Onde fica a chave? | No `.env`, que está no `.gitignore`. Nenhuma chave no código. |

---

## Prompt para gerar os slides

Cole o texto abaixo numa ferramenta de slides com IA (Gamma, Canva Magic Design, Copilot no PowerPoint,
Google Slides com Gemini, ChatGPT ou Claude):

```text
Crie uma apresentação de 11 slides em português do Brasil para um trabalho de faculdade sobre um
"Atendente Virtual de Restaurante com LangChain4j". Público: professor e turma de computação.
Estilo: limpo e moderno, com cores quentes inspiradas na Bahia (laranja-dendê #C2410C, areia #FDF6EC,
marrom escuro #2B2118) e um destaque roxo #7C3AED para o "modelo forte" e verde-azulado #0F766E para o
"modelo rápido". Pouco texto por slide (tópicos curtos), fonte grande, ícones simples. Inclua notas do
apresentador em cada slide.

Slide 1 – Capa
Título: "Sabores da Bahia: Atendente Virtual com LangChain4j"
Subtítulo: "Chamada de ferramentas, roteamento entre modelos e memória persistente"
Espaço para nomes dos integrantes, disciplina e data.

Slide 2 – O problema
- LLMs inventam preços, pedidos e status
- LLMs esquecem: cada requisição começa do zero
- Um modelo só para tudo: caro para o simples, fraco para o complexo
Solução: 3 técnicas com LangChain4j.

Slide 3 – O que é o LangChain4j
- Biblioteca Java que conecta o código a modelos de IA (Gemini, GPT, Ollama)
- Não é um modelo: é a "ponte"
- Declarativo: @Tool, @SystemMessage, @MemoryId
Analogia em destaque: "LangChain4j está para o LLM como o Spring Data JPA está para o banco de dados".

Slide 4 – Arquitetura
Diagrama de blocos: Navegador/Swagger → ChatController → AtendenteService → RoteadorModelos decide
entre "Modelo rápido (gemini-3.1-flash-lite)" e "Modelo forte (gemini-3.5-flash-lite, pensamento alto)".
Os dois compartilham: "Ferramentas @Tool" (ligadas a "Banco H2" e "API ViaCEP") e "Memória por usuário"
(ligada à "tabela conversa").
Rodapé: Java 21 · Spring Boot 3 · Spring Data JPA · H2 · LangChain4j 1.25 · Swagger

Slide 5 – Recurso 1: Chamada de ferramentas
- O modelo decide qual método Java chamar
- Ferramentas: verCardapio, buscarCep (ViaCEP), criarPedido, statusPedido, meusPedidos, alterarPedido
- Preço e total vêm do banco, nunca do modelo
- Segurança: usuarioId via @ToolMemoryId, invisível ao modelo
Trecho de código curto:
@Tool("Lista os pratos disponíveis no cardápio...")
public String verCardapio() { ... }

Slide 6 – Recurso 2: Roteamento entre modelos
Fluxograma: Mensagem → tem "troca/alter/cancel/reclama..." ou mais de 200 caracteres?
Sim → Modelo FORTE (roxo); Não → Modelo RÁPIDO (verde-azulado).
- Simples, previsível e testável
- Interface RoteadorModelos: dá para trocar por um classificador com IA

Slide 7 – Recurso 3: Memória persistente por usuário
- Histórico em JSON na tabela "conversa" (1 linha por usuário)
- Sobrevive a nova sessão e a reinício do servidor
- Os dois modelos compartilham a mesma memória
- Janela de ~20 mensagens, cortada por turnos inteiros
Ilustração: usuário Ana com o próprio histórico, usuário Bruno com outro, separados.

Slide 8 – Demonstração ao vivo
Lista numerada:
1. Cardápio → modelo rápido + verCardapio
2. Pedido com CEP → buscarCep + criarPedido (aparece no H2)
3. Trocar item → modelo forte, que lembra o pedido
4. Reiniciar o servidor → o atendente continua lembrando
5. Outro usuário → não vê o histórico nem os pedidos da Ana
Exemplo de log em fonte monoespaçada:
>> usuario=1 (Ana) modelo=forte motivo="palavra-chave 'troca'"
<< ferramentas=[statusPedido, alterarPedido] tempo=9630ms

Slide 9 – Desafios reais
- Gemini 3 exige "thought signatures" nas chamadas de ferramenta → módulo nativo do Gemini
- Janela de memória cortava no meio de um turno → MemoriaPorTurnos
- Provedor fora do ar → resposta 503 amigável sem corromper a memória
- Plano gratuito sobrecarregado → modelos configuráveis no .env

Slide 10 – Qualidade
- 61 testes automatizados, sem LLM e sem internet
- Modelos simulados ("modelo roteirizado"), ViaCEP simulado, H2 em memória
- Documentação da API com Swagger
- Nenhuma chave no código (.env fora do git)

Slide 11 – Conclusão
- Ferramentas dão fatos ao modelo
- Roteamento equilibra custo e qualidade
- Memória persistente dá continuidade
Frase final: "LangChain4j transforma um LLM genérico num atendente confiável, com poucas linhas de Java."
"Obrigado! Perguntas?"
```
