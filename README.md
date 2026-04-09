# Suporte Inteligente

[![CI](https://github.com/perracini/suporte-inteligente/actions/workflows/ci.yml/badge.svg)](https://github.com/perracini/suporte-inteligente/actions/workflows/ci.yml)

> **Projeto de portfolio** — arquitetura profissional com SOLID, testes, observabilidade,
> resiliencia e documentacao OpenAPI. Desenvolvido para demonstrar dominio em integracao
> Java + IA + mensageria em cenario realista.

Pipeline inteligente de analise de tickets de suporte com IA. Recebe tickets via REST,
processa assincronamente via Kafka e utiliza IA local (Ollama/Llama 3.2) para classificar
urgencia, categorizar por departamento e sugerir respostas aos atendentes.

**Sem Docker por padrao.** Kafka e PostgreSQL sobem automaticamente com a aplicacao (embarcados).
Existe um `Dockerfile` e `docker-compose.yml` opcionais para quem preferir containerizar —
veja a secao [Docker (opcional)](#docker-opcional) mais abaixo.

## Demo

### Swagger UI

![Swagger UI](docs/screenshots/swagger.png)

> Documentacao interativa com todos os endpoints, schemas e exemplos. Acesse em
> `http://localhost:8083/swagger-ui.html` com a aplicacao rodando.

### Fluxo real (curl)

```bash
# 1. Cria um ticket (HTTP 202 — retorna imediato)
$ curl -sS -X POST http://localhost:8083/api/tickets \
    -H "Content-Type: application/json" \
    -d '{"cliente":"Maria Silva","email":"maria@email.com","assunto":"Sistema fora do ar","descricao":"O sistema principal caiu e todos os usuarios estao sem acesso. Impacto total na operacao."}'

{
  "id": "f7d4e8c1-2b3a-4f5e-9d6a-1c2b3a4f5e6d",
  "status": "PENDENTE",
  "info": "Ticket enviado para analise. Consulte GET /api/tickets/{id} em alguns segundos."
}

# 2. Aguarda ~30s para o pipeline de 3 estagios da IA rodar...

# 3. Consulta o resultado (ja analisado)
$ curl -sS http://localhost:8083/api/tickets/f7d4e8c1-2b3a-4f5e-9d6a-1c2b3a4f5e6d

{
  "id": "f7d4e8c1-2b3a-4f5e-9d6a-1c2b3a4f5e6d",
  "cliente": "Maria Silva",
  "assunto": "Sistema fora do ar",
  "status": "ANALISADO",
  "urgencia": "CRITICA",
  "categoria": "TECNICO",
  "sugestaoResposta": "Ola Maria, recebemos seu ticket sobre o sistema fora do ar e classificamos como prioridade maxima. Nossa equipe tecnica ja foi acionada e estamos trabalhando na recuperacao do servico. Retornaremos com atualizacoes em breve.",
  "criadoEm": "2026-04-09T10:12:45",
  "analisadoEm": "2026-04-09T10:13:18"
}
```

![GIF do fluxo completo](docs/screenshots/demo.gif)

---

## Stack

- Java 17+ / Spring Boot 3.5.0
- Spring AI 1.1.4 + Ollama com Llama 3.2 (3B)
- Spring Kafka + Kafka embutido (spring-kafka-test em escopo compile)
- Spring Data JPA + PostgreSQL embarcado (io.zonky.test:embedded-postgres)
- Spring Boot Actuator + Micrometer (observabilidade)
- Spring Retry (retry com backoff exponencial + fallback)
- Caffeine Cache (cache de categorizacao)
- Semaphore-based Rate Limiter (limite de chamadas concorrentes)
- SpringDoc OpenAPI / Swagger UI (documentacao interativa)
- Bean Validation (jakarta.validation)
- `@RestControllerAdvice` (tratamento global de erros com responses padronizados)
- `@Transactional` (consistencia no processamento de tickets)
- Paginacao com Spring Data (`Pageable`, `Page`)
- Testes unitarios (Mockito + JUnit 5)
- Maven (wrapper incluso)

## Como rodar

1. Certifique-se de ter o modelo do Ollama:
   ```
   ollama pull llama3.2
   ```

2. Inicie o Ollama (se nao estiver rodando):
   ```
   ollama serve
   ```

3. Suba a aplicacao:
   ```
   ./mvnw spring-boot:run
   ```
   Kafka embutido sobe automaticamente na porta 9092.
   PostgreSQL embarcado sobe automaticamente (porta aleatoria).

4. Acesse a documentacao Swagger:
   ```
   http://localhost:8083/swagger-ui.html
   ```

5. Teste via curl ou Postman em `http://localhost:8083`

**Porta 8083** — diferente dos outros labs (8080 spring-ai, 8081 langchain4j, 8082 kafka-ai).

---

## Conceito: Pipeline de 3 estagios com IA

Diferente de uma classificacao simples (1 chamada a IA), este projeto executa **3 estagios
sequenciais** para cada ticket, cada um com um prompt especializado:

```
POST /api/tickets (retorna imediato: "ticket aceito")
       |
  Topico "tickets" (Kafka armazena o evento)
       |
  Consumer le o evento -> 3 estagios de IA:
       |
       |-- Estagio 1: Classificar URGENCIA (CRITICA, ALTA, MEDIA, BAIXA)
       |-- Estagio 2: Categorizar DEPARTAMENTO (FINANCEIRO, TECNICO, COMERCIAL, OUTROS)
       |-- Estagio 3: Gerar SUGESTAO DE RESPOSTA (texto profissional para o atendente)
       |
  Status atualizado: PENDENTE -> ANALISANDO -> ANALISADO
       |
  Topico "tickets-analisados" (resultado completo publicado)
       |
  Persistido no PostgreSQL
       |
GET /api/tickets/{id} (consulta resultado quando quiser)
GET /api/tickets/analisados (lista com filtros)
```

### Por que 3 estagios?

- **Separacao de responsabilidades** — cada service tem um unico papel e um prompt otimizado
- **Qualidade** — prompts curtos e focados produzem resultados mais precisos que um prompt unico
- **Extensibilidade** — adicionar um 4o estagio (ex: analise de sentimento) nao impacta os demais
- **Cache granular** — a categorizacao pode ser cacheada; urgencia e resposta nao

---

## Endpoints

### POST /api/tickets — Criar ticket

Recebe um ticket de suporte e envia para analise assincrona via Kafka. Retorna **HTTP 202 (Accepted)**.

**Body:**
```json
{
  "cliente": "Maria Silva",
  "email": "maria@email.com",
  "assunto": "Erro ao processar pagamento",
  "descricao": "Ao tentar finalizar a compra com cartao de credito, o sistema retorna erro 500."
}
```

**Resposta:**
```json
{
  "id": "uuid-gerado",
  "status": "PENDENTE",
  "info": "Ticket enviado para analise. Consulte GET /api/tickets/{id} em alguns segundos."
}
```

### GET /api/tickets/{id} — Buscar ticket por ID

Retorna o ticket com os dados de analise (se ja concluida).

**Resposta:**
```json
{
  "id": "uuid",
  "cliente": "Maria Silva",
  "email": "maria@email.com",
  "assunto": "Erro ao processar pagamento",
  "descricao": "...",
  "status": "ANALISADO",
  "urgencia": "ALTA",
  "categoria": "TECNICO",
  "sugestaoResposta": "Ola Maria, obrigado por entrar em contato...",
  "criadoEm": "2026-04-08T12:43:12",
  "analisadoEm": "2026-04-08T12:43:51"
}
```

### GET /api/tickets/analisados — Listar tickets analisados (paginado)

Retorna tickets analisados com **paginacao**. Aceita filtros opcionais.

**Parametros:**
- `urgencia` (opcional): CRITICA, ALTA, MEDIA, BAIXA
- `categoria` (opcional): FINANCEIRO, TECNICO, COMERCIAL, OUTROS
- `page` (opcional, default 0): numero da pagina
- `size` (opcional, default 20): itens por pagina
- `sort` (opcional, default criadoEm): campo de ordenacao (ex: `criadoEm,desc`)

**Exemplos:**
```
GET /api/tickets/analisados
GET /api/tickets/analisados?page=0&size=10
GET /api/tickets/analisados?urgencia=CRITICA&page=0&size=5
GET /api/tickets/analisados?categoria=FINANCEIRO&sort=criadoEm,desc
```

**Resposta paginada:**
```json
{
  "content": [ { ... tickets ... } ],
  "totalElements": 42,
  "totalPages": 5,
  "number": 0,
  "size": 10,
  "first": true,
  "last": false
}
```

### GET /api/metricas/ia — Metricas da IA

Retorna resumo consolidado das metricas de chamadas ao Ollama.

**Resposta:**
```json
{
  "totalChamadas": 6,
  "chamadaComSucesso": 6,
  "chamadaComErro": 0,
  "chamadaRejeitadaRateLimit": 0,
  "latenciaMediaMs": 12402,
  "latenciaMaxMs": 25493
}
```

### Swagger UI

Documentacao interativa com todos os endpoints, schemas e exemplos:
```
http://localhost:8083/swagger-ui.html
```

### Actuator

- `GET /actuator/health` — status da aplicacao (PostgreSQL, Kafka, disco)
- `GET /actuator/metrics` — lista de metricas disponiveis
- `GET /actuator/metrics/ai.chat.duration` — latencia das chamadas a IA

---

## Conceito: Cache na categorizacao

O cache Caffeine e aplicado apenas no `CategorizadorServiceImpl`, usando o **assunto do ticket**
(em lowercase) como chave:

```java
@Cacheable(value = "categorizacoes", key = "#assunto.toLowerCase()")
public String categorizar(String assunto, String descricao) { ... }
```

**Por que cachear a categorizacao mas nao urgencia/resposta?**

- **Categorizacao** — tickets com o mesmo assunto ("Erro ao processar pagamento") tendem a cair
  na mesma categoria (FINANCEIRO ou TECNICO). O cache evita chamadas redundantes a IA.
- **Urgencia** — depende do contexto especifico da descricao. Dois tickets com mesmo assunto
  podem ter urgencias diferentes (ex: "bug cosmetico" vs "bug que derrubou producao").
- **Resposta** — precisa ser personalizada por ticket. Cachear seria entregar a mesma
  resposta para clientes diferentes.

**Configuracao:**
- TTL: 600s (10 min) — `expireAfterWrite=600s`
- Max entries: 200

---

## Conceito: Resiliencia nas chamadas a IA

### Retry com fallback

```java
@Retryable(maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
public String chat(String systemPrompt, String userMessage) { ... }

@Recover
public String chatFallback(Exception e, String systemPrompt, String userMessage) {
    return "ERRO: Servico de IA indisponivel no momento.";
}
```

- 3 tentativas com backoff exponencial: 2s, 4s, 8s
- Se todas falharem, o fallback retorna mensagem de erro
- O ticket e salvo com `StatusTicket.ERRO` para reprocessamento posterior

### Rate Limiting

```java
private final Semaphore semaphore = new Semaphore(2); // max 2 chamadas simultaneas
```

- Ollama local e single-threaded — mais de 2 chamadas simultaneas nao melhora performance
- Chamadas excedentes sao rejeitadas imediatamente (nao-bloqueante)
- Metricas de rejeicao via `ai.chat.rejected`

---

## Conceito: Tratamento global de erros

O `GlobalExceptionHandler` (`@RestControllerAdvice`) centraliza o tratamento de erros em toda a API,
retornando sempre o mesmo formato de resposta (`ErrorResponse`):

```json
{
  "timestamp": "2026-04-08T15:25:49",
  "status": 404,
  "mensagem": "Ticket nao encontrado: abc-123",
  "path": "/api/tickets/abc-123"
}
```

| Excecao | HTTP Status | Quando |
|---|---|---|
| `TicketNaoEncontradoException` | 404 | ID inexistente em GET ou processamento |
| `MethodArgumentNotValidException` | 400 | Body do POST com campos invalidos |
| `RateLimitExceededException` | 429 | Limite de chamadas simultaneas excedido |
| `Exception` (generica) | 500 | Erro inesperado (logado com stack trace) |

---

## Conceito: Contextos de transacao

O metodo `processar()` do `TicketServiceImpl` **nao e `@Transactional`**. Ele executa em
tres contextos distintos, propositalmente separados:

```
[TX curta 1 — REQUIRED]   marcar ticket como ANALISANDO  -> commit
[sem TX]                  executar 3 chamadas a IA (30s) -> I/O externo
[TX curta 2 — REQUIRED]   salvar resultado + afterCommit -> commit + publish Kafka
```

**Por que nao usar um unico `@Transactional` no metodo inteiro:**

- **Transacao longa segura connection do pool** — a IA local leva 10-30s, e com
  `@Retryable` (3 tentativas com backoff) pode chegar a 40s por estagio. Dez tickets
  paralelos esgotariam o HikariCP default (10 conexoes) e travariam toda a API.
- **Status `ANALISANDO` nunca seria visivel** — dentro de uma unica transacao, os
  dois `save()` sao vistos pelo banco apenas no commit final. O estado intermediario
  morreria em memoria, nunca refletido em quem fizesse `GET /api/tickets/{id}`.
- **Evento fantasma no Kafka** — publicar antes do commit permite que o consumidor
  receba um evento que nao corresponde a dado persistido (caso o commit falhe depois).
  Usamos `TransactionSynchronizationManager.registerSynchronization()` com callback
  `afterCommit()` — o evento so sai depois do commit bem-sucedido.

**Por que `TransactionTemplate` em vez de chamar metodos `@Transactional` separados:**

`@Transactional` funciona via proxy AOP do Spring — chamadas entre metodos da mesma
classe (self-invocation) nao passam pelo proxy e a anotacao e ignorada silenciosamente.
`TransactionTemplate` e transacao programatica e evita esse problema sem precisar
extrair logica para outro bean.

**Onde `@Transactional` continua sendo usado:**

- `criar()` — operacao simples com um unico `save()` + publicacao apos commit
- `buscarPorId()`, `listarAnalisados()` — marcados como `@Transactional(readOnly = true)`
  para otimizar sessoes de leitura do Hibernate

---

## Conceito: Testes unitarios + integracao

O projeto tem **duas camadas de teste** com propositos distintos e complementares:

```
Tests run: 21, Failures: 0, Errors: 0
```

### Testes unitarios (17 testes — `service/impl/*Test.java`)

Isolam cada classe de seus colaboradores via Mockito. Rapidos (milissegundos),
nao sobem Spring, nao tocam Postgres nem Kafka.

| Classe de teste | O que valida |
|---|---|
| `ClassificadorUrgenciaServiceImplTest` | Extracao de CRITICA/ALTA/MEDIA/BAIXA da resposta da IA, fallback para MEDIA |
| `CategorizadorServiceImplTest` | Extracao de FINANCEIRO/TECNICO/COMERCIAL/OUTROS, fallback para OUTROS |
| `TicketServiceImplTest` | Criacao com status PENDENTE, processamento com 3 estagios, tratamento de erro da IA, busca por ID inexistente |

### Teste de integracao (4 testes — `integration/TicketFluxoCompletoIntegrationTest`)

Sobe o contexto Spring completo (`@SpringBootTest` + `MockMvc`) com Postgres e
Kafka embutidos. Mocka apenas o `OllamaGateway` (`@MockitoBean`) para nao depender
do Ollama local no CI. Valida o fluxo real ponta a ponta:

```
POST /api/tickets -> HTTP 202
   -> TicketKafkaGateway publica no topico "tickets"
   -> TicketConsumer le o evento
   -> TicketServiceImpl.processar() em 3 contextos transacionais
   -> 3 chamadas ao OllamaGateway mockado
   -> persistencia no Postgres
   -> afterCommit publica em "tickets-analisados"
GET /api/tickets/{id} -> HTTP 200 com status ANALISADO
```

O polling com Awaitility (`await().untilAsserted(...)`) aguarda o processamento
assincrono do consumer Kafka.

| Cenario | O que valida |
|---|---|
| `deveCriarProcessarEConsultarTicketComSucesso` | Fluxo completo: HTTP POST -> Kafka -> consumer -> 3 estagios IA -> DB -> HTTP GET |
| `deveMarcarTicketComoErroQuandoIAFalha` | Resiliencia: IA lanca excecao -> ticket fica em ERRO sem quebrar |
| `deveRetornar400QuandoPayloadInvalido` | Bean Validation + GlobalExceptionHandler |
| `deveRetornar404QuandoTicketInexistente` | Excecao de negocio mapeada para 404 |

### Unitarios vs. integracao — comparativo

| Criterio | Unitario | Integracao |
|---|---|---|
| **Velocidade** | ~50ms por teste | ~10s por teste (setup do contexto) |
| **Sobe Spring?** | Nao | Sim (`@SpringBootTest`) |
| **Toca Postgres?** | Nao (repository mockado) | Sim (embedded) |
| **Toca Kafka?** | Nao (gateway mockado) | Sim (embedded) |
| **Mocka IA?** | Sim (gateway Mockito) | Sim (`@MockitoBean`) |
| **O que valida bem** | Logica de extracao, branching, exceptions, edge cases | Serializacao JSON, AOP transacional, `@KafkaListener`, Bean Validation, handlers globais |
| **O que *nao* valida** | Integracao entre camadas, serializacao, wiring do Spring | Casos extremos unitarios (custaria caro rodar um contexto por caso) |
| **Quando quebra** | Mudou logica da classe | Mudou a "fiacao" do sistema ou algum contrato entre camadas |

As duas camadas se complementam: unitarios cobrem a logica interna com velocidade,
integracao cobre o wiring e os contratos entre componentes reais. **Nenhuma das duas
sozinha e suficiente** — unitarios podem passar enquanto o sistema nao sobe (ex.:
bean nao encontrado), e integracao e caro demais para cobrir todos os ramos de um
metodo.

Executar:
```
./mvnw test                                              # tudo
./mvnw test -Dtest='*ServiceImplTest'                    # so unitarios
./mvnw test -Dtest='TicketFluxoCompletoIntegrationTest'  # so integracao
```

---

## CI/CD (GitHub Actions)

O projeto tem um pipeline de CI em [.github/workflows/ci.yml](.github/workflows/ci.yml) que roda
automaticamente a cada push no `master` e a cada pull request aberto contra `master`:

```yaml
- Checkout do repositorio
- Setup JDK 17 Temurin + cache do ~/.m2
- ./mvnw test  (rodando os 21 testes, incluindo integracao com Kafka e Postgres embutidos)
- Upload dos surefire-reports em caso de falha (para debug)
```

O badge no topo do README reflete o estado da ultima build no `master`. Quando
o pipeline quebra, o commit aparece com um X vermelho no GitHub e o badge muda
para "failing".

**Por que isso importa:** os testes de integracao sobem Postgres e Kafka de
verdade (mesmo que embutidos). Isso significa que o CI nao esta apenas
compilando — esta validando o fluxo real HTTP -> Kafka -> consumer -> persistencia,
com `@KafkaListener`, `@Transactional`, serializacao JSON e Bean Validation, a
cada commit. Se algum dos contratos entre camadas quebra, o pipeline pega antes
de bater no merge.

**Sem secrets necessarios:** como toda infraestrutura e embutida e a IA e
mockada nos testes via `@MockitoBean`, o pipeline roda 100% offline e
reprodutivel, sem dependencia de API keys ou servicos externos.

---

## Docker (opcional)

O projeto roda **sem Docker** por padrao — Kafka e Postgres sao embutidos, entao
`./mvnw spring-boot:run` e tudo que voce precisa. O Dockerfile e o docker-compose.yml
estao aqui como **referencia opcional** para demonstrar:

1. **Containerizacao multi-stage** — build com Maven + runtime com JRE slim, imagem final pequena
2. **Boas praticas** — usuario nao-root, cache de dependencias via `dependency:go-offline`
3. **A escolha de embedded foi consciente** — o compose mostra em comentarios como
   seria "quebrar" a infraestrutura em servicos separados (postgres/kafka/ollama containers)
   se o projeto fosse para producao real

**Rodar com Docker:**
```bash
docker compose up --build
# App disponivel em http://localhost:8083
```

Ao rodar containerizado, Kafka e Postgres continuam embutidos no mesmo container
(sao iniciados no main do Spring). Para quebrar em servicos desacoplados
"de verdade", basta descomentar os servicos no `docker-compose.yml` e remover
as classes `EmbeddedKafkaConfig` e `DatabaseConfig` — o restante do codigo nao muda.

---

## Estrutura do projeto

```
src/main/java/com/rafaelperracini/suporteinteligente/
├── SuporteInteligenteApplication.java        # Main (@EnableRetry, @EnableCaching)
├── config/
│   ├── DatabaseConfig.java                   # PostgreSQL embarcado
│   ├── EmbeddedKafkaConfig.java              # Kafka embutido (sem Docker)
│   ├── OpenApiConfig.java                    # Swagger/OpenAPI info
│   └── RateLimiterConfig.java                # Rate limiter via Semaphore
├── controller/
│   ├── TicketController.java                 # REST endpoints + OpenAPI annotations
│   └── MetricasController.java               # GET /api/metricas/ia
├── dto/
│   ├── TicketRequest.java                    # Input (record + @Schema + @Valid)
│   ├── TicketResponse.java                   # Confirmacao de criacao
│   ├── TicketAnalisadoResponse.java          # Resultado completo da analise
│   └── ErrorResponse.java                    # Resposta padronizada de erro
├── entity/
│   ├── TicketEntity.java                     # JPA entity (tabela "tickets")
│   └── StatusTicket.java                     # Enum (PENDENTE, ANALISANDO, ANALISADO, ERRO)
├── gateway/
│   ├── OllamaGateway.java                   # Interface — chamadas ao LLM
│   ├── TicketKafkaGateway.java              # Interface — publicacao nos topicos
│   └── impl/
│       ├── OllamaGatewayImpl.java           # Impl — ChatClient + retry + metricas
│       └── TicketKafkaGatewayImpl.java      # Impl — KafkaTemplate + ObjectMapper
├── exception/
│   ├── TicketNaoEncontradoException.java    # Exception de negocio (404)
│   └── GlobalExceptionHandler.java          # @RestControllerAdvice — tratamento global
├── kafka/
│   └── TicketConsumer.java                   # Listener — deserializa e delega ao Service
├── repository/
│   └── TicketRepository.java                # Spring Data JPA (queries por status/urgencia/categoria)
└── service/
    ├── TicketService.java                    # Interface — criacao, processamento, consulta
    ├── ClassificadorUrgenciaService.java     # Interface — classificacao de urgencia
    ├── CategorizadorService.java             # Interface — categorizacao por departamento
    ├── GeradorRespostaService.java           # Interface — geracao de resposta sugerida
    └── impl/
        ├── TicketServiceImpl.java            # Orquestra os 3 estagios + persistencia
        ├── ClassificadorUrgenciaServiceImpl.java  # Prompt: CRITICA/ALTA/MEDIA/BAIXA
        ├── CategorizadorServiceImpl.java     # Prompt: FINANCEIRO/TECNICO/COMERCIAL/OUTROS + cache
        └── GeradorRespostaServiceImpl.java   # Prompt: resposta profissional e empatica
```

## Arquitetura (SOLID)

- **Controller** — apenas HTTP, delega ao Service. Anotacoes OpenAPI para documentacao.
- **Service (TicketService)** — orquestra criacao, processamento (3 estagios) e consulta.
- **Service (Classificador/Categorizador/Gerador)** — cada um com prompt especializado (SRP).
- **Gateway (OllamaGateway)** — encapsula chamadas ao LLM com retry, metricas e rate limiting.
- **Gateway (TicketKafkaGateway)** — encapsula publicacao nos topicos Kafka.
- **Repository (TicketRepository)** — Spring Data JPA com queries derivadas.
- **Consumer** — listener Kafka: apenas deserializa e delega ao Service.
- **Entity** — JPA entity com ciclo de vida via `StatusTicket` enum.
- **DTOs** — records imutaveis com `@Schema` (Swagger) e `@Valid` (Bean Validation).
- **Config** — cada infraestrutura isolada em sua propria classe de configuracao.

---

## Exemplos de teste

**Ticket tecnico urgente:**
```bash
curl -X POST http://localhost:8083/api/tickets \
  -H "Content-Type: application/json" \
  -d '{"cliente": "Maria Silva", "email": "maria@email.com", "assunto": "Sistema fora do ar", "descricao": "O sistema principal caiu e todos os usuarios estao sem acesso. Impacto total na operacao."}'
```

**Ticket comercial simples:**
```bash
curl -X POST http://localhost:8083/api/tickets \
  -H "Content-Type: application/json" \
  -d '{"cliente": "Joao Santos", "email": "joao@email.com", "assunto": "Duvida sobre precos", "descricao": "Gostaria de saber se existe desconto para plano anual."}'
```

**Ticket financeiro:**
```bash
curl -X POST http://localhost:8083/api/tickets \
  -H "Content-Type: application/json" \
  -d '{"cliente": "Ana Costa", "email": "ana@email.com", "assunto": "Cobranca indevida", "descricao": "Fui cobrada duas vezes no cartao de credito pela mesma fatura de janeiro."}'
```

**Consultar um ticket especifico (aguardar ~30s para IA processar):**
```bash
curl http://localhost:8083/api/tickets/{id}
```

**Listar todos os analisados:**
```bash
curl http://localhost:8083/api/tickets/analisados
```

**Filtrar por urgencia e categoria:**
```bash
curl "http://localhost:8083/api/tickets/analisados?urgencia=CRITICA&categoria=TECNICO"
```
