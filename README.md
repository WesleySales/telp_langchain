# Atendente Virtual de Restaurante (LangChain4j)

Atendente virtual do restaurante **Sabores da Bahia**. O cliente conversa em linguagem natural e o atendente
mostra o cardápio, cria e altera pedidos, consulta o status e valida o CEP de entrega.

O projeto demonstra três recursos do LangChain4j:

| Recurso | Onde está |
|---|---|
| **Chamada de funções**: métodos `@Tool` que o modelo decide chamar | `ai/RestauranteTools.java` |
| **Roteamento entre modelos**: mensagens simples vão para o modelo rápido; reclamações, alterações e mensagens longas vão para o forte | `ai/RoteadorModelos.java`, `ai/RoteadorPorRegras.java` |
| **Memória persistente por usuário**: histórico no banco, recarregado em nova sessão ou após reiniciar, e compartilhado pelos dois modelos | `repository/JpaChatMemoryStore.java`, `ai/MemoriaPorTurnos.java`, `config/AtendenteConfig.java` |

**Stack:** Java 21, Spring Boot 3.5.16, LangChain4j 1.25.0 (módulos Google Gemini e OpenAI), Spring Data JPA, H2 em arquivo,
springdoc-openapi (Swagger) 2.10.2 e Maven (com wrapper, sem precisar instalar o Maven).

---

## Estrutura

```
src/main/java/br/com/restaurante/
├── ai/            LangChain4j: Atendente (AI Service), AtendentesPorModelo, RoteadorModelos/RoteadorPorRegras,
│                  TipoModelo, MemoriaPorTurnos, RestauranteTools
├── config/        ModelosConfig (modelos rápido e forte), AtendenteConfig (AI Services + memória),
│                  ModelosProperties, RoteadorProperties, OpenApiConfig
├── controllers/   UsuarioController, ChatController, TratadorDeErros
├── dto/           requisições e respostas da API, ItemSolicitadoDTO (parâmetro das tools), EnderecoDTO
├── entities/      Usuario, Conversa, Prato, Pedido, ItemPedido, StatusPedido
├── exceptions/    RegraNegocioException, UsuarioNaoEncontradoException
├── repository/    repositórios Spring Data + JpaChatMemoryStore
└── services/      AtendenteService, PedidoService, CardapioService, ViaCepService, UsuarioService
src/main/resources/
├── application.yml
├── data.sql       10 pratos baianos
└── static/index.html  página de chat
```

### Como funciona uma mensagem

```
POST /chat {usuarioId, mensagem}
  → AtendenteService
      → RoteadorPorRegras  decide RAPIDO ou FORTE
      → Atendente (rápido ou forte)  ← mesmas tools + mesmo ChatMemoryProvider
          → MemoriaPorTurnos(id = usuarioId, ~20 mensagens) ↔ JpaChatMemoryStore ↔ tabela conversa
          → o modelo chama @Tools (verCardapio, criarPedido, buscarCep...)
  → log: usuário, modelo escolhido, ferramentas chamadas
  ← {resposta, modelo, ferramentas}
```

- **O usuarioId não vem do cliente.** As ferramentas recebem o id por `@ToolMemoryId`: é o mesmo `@MemoryId`
  da conversa, preenchido pela aplicação. Esse parâmetro nem aparece no schema enviado ao modelo, então digitar
  "sou o usuário 5" não dá acesso aos pedidos de outra pessoa.
- **Preços e status vêm do banco.** O `@SystemMessage` manda usar as ferramentas, e o `criarPedido` calcula o
  total com os preços cadastrados e revalida o CEP no ViaCEP.
- Erros de negócio (prato inexistente, CEP inválido, pedido já em preparo) voltam ao modelo como texto, e ele
  explica o problema ao cliente.

---

## Configurar o provedor de modelos

O projeto usa **dois modelos do Google Gemini**, ambos com a **mesma chave**:

| Papel | Modelo padrão | Pensamento |
|---|---|---|
| rápido | `gemini-3.1-flash-lite` | `low` |
| forte | `gemini-3.5-flash-lite` (mais novo e mais capaz) | `high` (raciocina mais antes de responder) |

### Passo a passo (Gemini)

1. Gere uma chave grátis em https://aistudio.google.com/apikey
2. Na raiz do projeto, copie `.env.example` para `.env` (se ainda não existir) e cole a chave:
   ```properties
   GEMINI_API_KEY=sua_chave_aqui
   ```
3. Rode a aplicação. O arquivo `.env` está no `.gitignore`, então **a chave nunca vai para o git**.

Se faltar a chave, a inicialização mostra o aviso `Modelo rapido sem chave de API!` e o chat responde
"atendente indisponível".

O LangChain4j não tem modelos próprios: ele conversa com o provedor pela API. Cada modelo escolhe seu provedor:

- `gemini` (padrão): módulo nativo `langchain4j-google-ai-gemini`. Os modelos Gemini 3 e posteriores exigem que
  as "thought signatures" das chamadas de ferramenta voltem na requisição seguinte. O endpoint do Gemini
  compatível com OpenAI, usado pelo módulo OpenAI, descarta essas assinaturas e falha com
  `missing a thought_signature`. Por isso o Gemini usa o módulo nativo.
- `openai`: módulo `langchain4j-open-ai`, para qualquer API compatível com a da OpenAI (OpenAI, Ollama...).

### Variáveis disponíveis

Podem ir no `.env` ou como variáveis de ambiente. As variáveis de ambiente têm prioridade.

| Variável | Padrão |
|---|---|
| `GEMINI_API_KEY` | (vazio): chave usada pelos dois modelos |
| `MODELO_RAPIDO_NOME` / `MODELO_FORTE_NOME` | `gemini-3.1-flash-lite` / `gemini-3.5-flash-lite` |
| `MODELO_RAPIDO_PENSAMENTO` / `MODELO_FORTE_PENSAMENTO` | `low` / `high` (só Gemini: `minimal`, `low`, `medium`, `high`) |
| `MODELO_RAPIDO_PROVEDOR` / `MODELO_FORTE_PROVEDOR` | `gemini` (ou `openai`) |
| `MODELO_RAPIDO_BASE_URL` / `MODELO_FORTE_BASE_URL` | (vazio): obrigatório só com `openai` |
| `MODELO_RAPIDO_API_KEY` / `MODELO_FORTE_API_KEY` | o valor de `GEMINI_API_KEY` |
| `MODELO_TIMEOUT_SEGUNDOS` | `120` |
| `MODELO_LOG_REQUISICOES` | `false` (use `true` para ver o JSON trocado com o provedor) |

> **Sobre o plano gratuito do Gemini (testado em 20/12/2026):** os modelos maiores (`gemini-3.8-flash`,
> `gemini-3.6-flash`, `gemini-helium`, `gemini-4-hydrogen`) alternavam entre "high demand" (503) e timeout, e
> `gemini-4-neon`/`gemini-4-carbon` não estão no plano gratuito (429). Os modelos "lite" responderam sempre
> em poucos segundos, por isso são o padrão. Se quiser outro modelo forte, troque `MODELO_FORTE_NOME` no `.env`.
> Os nomes mudam com o tempo; confira em https://ai.google.dev/gemini-api/docs/models

### Outros provedores (opcional)

**OpenAI**, no `.env`:
```properties
MODELO_RAPIDO_PROVEDOR=openai
MODELO_RAPIDO_BASE_URL=https://api.openai.com/v1
MODELO_RAPIDO_API_KEY=sk-...
MODELO_RAPIDO_NOME=gpt-4o-mini
MODELO_FORTE_PROVEDOR=openai
MODELO_FORTE_BASE_URL=https://api.openai.com/v1
MODELO_FORTE_API_KEY=sk-...
MODELO_FORTE_NOME=gpt-4o
```

**Ollama (local)**: instale o Ollama, rode `ollama pull llama3.2` e `ollama pull qwen2.5:7b`, e no `.env`:
```properties
MODELO_RAPIDO_PROVEDOR=openai
MODELO_RAPIDO_BASE_URL=http://localhost:11434/v1
MODELO_RAPIDO_API_KEY=ollama
MODELO_RAPIDO_NOME=llama3.2
MODELO_FORTE_PROVEDOR=openai
MODELO_FORTE_BASE_URL=http://localhost:11434/v1
MODELO_FORTE_API_KEY=ollama
MODELO_FORTE_NOME=qwen2.5:7b
```

---

## Como rodar

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

| Endereço | O quê |
|---|---|
| http://localhost:8080 | página de chat |
| http://localhost:8080/swagger-ui.html | documentação Swagger (dá para testar a API por lá) |
| http://localhost:8080/h2-console | console do banco: JDBC URL `jdbc:h2:file:./data/restaurante;AUTO_SERVER=TRUE`, usuário `sa`, senha vazia |

O banco fica em `./data/restaurante.mv.db`. Para começar do zero, pare a aplicação e apague a pasta `data/`.

### Testes

```bash
./mvnw test
```

Os testes não precisam de LLM nem de internet. O banco é H2 em memória, o ViaCEP é simulado com
`MockRestServiceServer` e os modelos são trocados por um `ModeloRoteirizado` que segue um roteiro de respostas
e chamadas de ferramenta:

- `JpaChatMemoryStoreTest`: grava e recupera por usuário, isola usuários, sobrevive a "reinício" e preserva as
  assinaturas de pensamento do Gemini.
- `MemoriaPorTurnosTest`: a janela corta turnos inteiros e o histórico sempre começa numa mensagem do cliente.
- `RoteadorPorRegrasTest`: palavras-chave, tamanho, acentos e maiúsculas.
- `RestauranteToolsTest`: as ferramentas com repositórios reais no H2 (criação, total, alteração, isolamento
  entre usuários, CEP inválido).
- `AtendenteServiceTest`: o AI Service real com modelos falsos (roteamento, tools, memória compartilhada entre
  os modelos, reinício, isolamento, falha do provedor).
- `ChatControllerTest` e `AplicacaoIntegracaoTest`: API, validação, erros, Swagger e página estática.

---

## Exemplos com curl

```bash
# 1) Entrar (cria ou retorna o usuário pelo telefone)
curl -X POST localhost:8080/usuarios -H "Content-Type: application/json" \
     -d '{"nome": "Ana", "telefone": "71999990001"}'
# → {"id":1,"nome":"Ana","telefone":"71999990001","criadoEm":"..."}

# 2) Conversar
curl -X POST localhost:8080/chat -H "Content-Type: application/json" \
     -d '{"usuarioId": 1, "mensagem": "Qual o cardapio de hoje?"}'
# → {"resposta":"...","modelo":"rapido","ferramentas":["verCardapio"]}

# 3) Histórico salvo
curl localhost:8080/chat/1/historico
```

> **Windows / Git Bash:** o curl do terminal pode enviar acentos fora do UTF-8, e a API responde "JSON inválido".
> Nesse caso, salve o corpo num arquivo UTF-8 e use `--data-binary @mensagem.json`, ou teste pelo Swagger ou
> pela página.

---

## Roteiro de demonstração

> Roteiro completo da apresentação, com falas, perguntas prováveis e prompt para gerar os slides: [docs/APRESENTACAO.md](docs/APRESENTACAO.md)

Deixe o terminal visível: cada mensagem gera um log como este:

```
>> usuario=1 (Ana) modelo=rapido motivo="mensagem simples" mensagem="Qual o cardápio?"
<< usuario=1 modelo=rapido ferramentas=[verCardapio] tempo=1840ms
   tool verCardapio args={} -> Cardápio de hoje: - Abará (R$ 16,00): ...
```

1. **Cardápio (modelo rápido + `verCardapio`).** Na página, entre como *Ana / 71999990001* e pergunte
   *"Qual o cardápio?"*. A resposta vem com o selo **modelo rapido** e a ferramenta `verCardapio()`.
2. **Pedido com CEP (`buscarCep` + `criarPedido`).** *"Quero 2 acarajés e 1 moqueca de peixe para entregar no
   CEP 40010-000, número 10"*. O atendente valida o CEP, confirma o endereço e cria o pedido. No H2 console:
   `SELECT * FROM PEDIDO; SELECT * FROM ITEM_PEDIDO;`
3. **Alteração (modelo forte, que lembra o pedido).** *"Quero trocar a moqueca por um bobó de camarão"*.
   A palavra "trocar" leva ao **modelo forte**, que usa o histórico gravado pelo rápido para saber qual é o
   pedido e chama `statusPedido` e `alterarPedido`. O log mostra `motivo="palavra-chave 'troca' em 'trocar'"`.
4. **Reiniciar a aplicação.** Pare com Ctrl+C e rode `./mvnw spring-boot:run` de novo. Entre outra vez como
   Ana (mesmo telefone): a página mostra o histórico recuperado do banco. Pergunte *"Qual era mesmo o meu
   pedido?"* e o atendente responde com base na memória persistida (tabela `CONVERSA`).
5. **Outro usuário não vê o histórico.** Clique em *Trocar usuário* e entre como *Bruno / 71999990002*.
   O chat começa vazio. Pergunte *"Qual é o meu pedido?"*: o atendente não conhece o pedido da Ana, e
   `meusPedidos` só lista os pedidos do Bruno.

### Observações

- Se o provedor de modelos estiver fora do ar ou sobrecarregado, a API responde `503` com uma mensagem amigável,
  e a pergunta não fica pendurada no histórico. No plano gratuito do Gemini isso pode acontecer de vez em quando:
  espere alguns segundos e repita. **Faça o roteiro uma vez antes da apresentação.**
- A janela de memória (~20 mensagens, `atendente.janela-memoria`) corta por turnos inteiros: o Gemini recusa um
  histórico que comece no meio de uma chamada de ferramenta.
- Os IDs gerados pelo H2 em modo arquivo podem pular (por exemplo de 1 para 33) depois de reiniciar a
  aplicação. É o cache de sequência do H2 e não afeta o funcionamento.
- Para trocar o roteador por um classificador com LLM, crie outra implementação de `RoteadorModelos`,
  registre como bean e remova o `@Service` de `RoteadorPorRegras`.
