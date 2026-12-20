# Atendente Virtual de Restaurante (LangChain4j)

Atendente virtual do restaurante **Sabores da Bahia**. O cliente conversa em linguagem natural e o atendente
mostra o cardápio, cria e altera pedidos, consulta o status e valida o CEP de entrega.

O projeto demonstra três recursos do LangChain4j:

| Recurso | Onde está |
|---|---|
| **Chamada de funções**: métodos `@Tool` que o modelo decide chamar | `services/RestauranteTools.java` |
| **Roteamento entre modelos**: mensagens simples vão para o modelo rápido; reclamações, alterações e mensagens longas vão para o forte | `services/RoteadorModelos.java`, `services/RoteadorPorRegras.java` |
| **Memória persistente por usuário**: histórico no banco, recarregado em nova sessão ou após reiniciar, e compartilhado pelos dois modelos | `repository/JpaChatMemoryStore.java`, `config/AtendenteConfig.java` |

**Stack:** Java 21, Spring Boot 3.5.16, LangChain4j 1.25.0 (módulo OpenAI), Spring Data JPA, H2 em arquivo,
springdoc-openapi (Swagger) 2.10.2 e Maven (com wrapper, sem precisar instalar o Maven).

---

## Estrutura

```
src/main/java/br/com/restaurante/
├── config/        ModelosConfig (modelos rápido e forte), AtendenteConfig (AI Services + memória),
│                  ModelosProperties, RoteadorProperties, OpenApiConfig
├── controllers/   UsuarioController, ChatController, TratadorDeErros
├── dto/           requisições e respostas da API, ItemSolicitadoDTO (parâmetro das tools), EnderecoDTO
├── entity/        Usuario, Conversa, Prato, Pedido, ItemPedido, StatusPedido
├── repository/    repositórios Spring Data + JpaChatMemoryStore
└── services/      Atendente (AI Service), AtendenteService, RoteadorModelos/RoteadorPorRegras,
                   RestauranteTools, PedidoService, CardapioService, ViaCepService, UsuarioService, HistoricoService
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
          → MessageWindowChatMemory(id = usuarioId, 20 mensagens) ↔ JpaChatMemoryStore ↔ tabela conversa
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

Os dois modelos usam o módulo OpenAI do LangChain4j, que funciona com qualquer API compatível com a da OpenAI.
Tudo é configurado por variáveis de ambiente, e não há chave no código:

| Variável | Padrão |
|---|---|
| `MODELO_RAPIDO_BASE_URL` / `MODELO_FORTE_BASE_URL` | `http://localhost:11434/v1` (Ollama) |
| `MODELO_RAPIDO_API_KEY` / `MODELO_FORTE_API_KEY` | `ollama` |
| `MODELO_RAPIDO_NOME` / `MODELO_FORTE_NOME` | `llama3.2` / `qwen2.5:14b` |
| `MODELO_TIMEOUT_SEGUNDOS` | `120` |
| `MODELO_LOG_REQUISICOES` | `false` (use `true` para ver o JSON trocado com o provedor) |

> Os modelos precisam suportar **chamada de ferramentas** (tool calling).

### Opção 1: Ollama (local e gratuito)

```bash
ollama pull llama3.2
ollama pull qwen2.5:14b     # se a máquina for modesta, use qwen2.5:7b e ajuste MODELO_FORTE_NOME
```
Com os padrões acima não é preciso configurar mais nada.

### Opção 2: OpenAI

PowerShell:
```powershell
$env:MODELO_RAPIDO_BASE_URL="https://api.openai.com/v1"; $env:MODELO_RAPIDO_API_KEY="sk-..."; $env:MODELO_RAPIDO_NOME="gpt-4o-mini"
$env:MODELO_FORTE_BASE_URL="https://api.openai.com/v1";  $env:MODELO_FORTE_API_KEY="sk-...";  $env:MODELO_FORTE_NOME="gpt-4o"
```

### Opção 3: Google Gemini (endpoint compatível com OpenAI)

```powershell
$env:MODELO_RAPIDO_BASE_URL="https://generativelanguage.googleapis.com/v1beta/openai/"; $env:MODELO_RAPIDO_API_KEY="SUA_CHAVE"; $env:MODELO_RAPIDO_NOME="gemini-2.5-flash-lite"
$env:MODELO_FORTE_BASE_URL="https://generativelanguage.googleapis.com/v1beta/openai/";  $env:MODELO_FORTE_API_KEY="SUA_CHAVE";  $env:MODELO_FORTE_NOME="gemini-2.5-flash"
```

(No bash/Linux/macOS use `export VAR=valor`.) Os nomes de modelo acima são exemplos; confira os disponíveis no
seu provedor. Dá para combinar provedores, por exemplo rápido no Ollama e forte na OpenAI.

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

- `JpaChatMemoryStoreTest`: grava e recupera por usuário, isola usuários, sobrevive a "reinício".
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

- Se o provedor de modelos estiver fora do ar, a API responde `503` com uma mensagem amigável, e a pergunta
  não fica pendurada no histórico.
- Os IDs gerados pelo H2 em modo arquivo podem pular (por exemplo de 1 para 33) depois de reiniciar a
  aplicação. É o cache de sequência do H2 e não afeta o funcionamento.
- Para trocar o roteador por um classificador com LLM, crie outra implementação de `RoteadorModelos`,
  registre como bean e remova o `@Service` de `RoteadorPorRegras`.
