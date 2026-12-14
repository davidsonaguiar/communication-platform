# TMF681 Communication Platform

Plataforma distribuida em Java/Spring para criar, agendar, despachar e acompanhar comunicacoes conforme a especificacao TM Forum TMF681 (Communication Management).

O projeto separa a API e a escrita no banco do processamento assincrono com Kafka. Isso permite:

- escrita atomica entre a mensagem e o evento transactional outbox;
- entrega confiavel de eventos ao Kafka;
- retries nao bloqueantes e mensagem final em DLT;
- despachos independentes por canal;
- idempotencia na criacao de mensagens;
- notificacoes de mudanca de estado por webhooks;
- escalonamento horizontal do relay com PostgreSQL `FOR UPDATE SKIP LOCKED`.

## Stack

| Tecnologia | Uso |
|---|---|
| Java 21 | Versao definida nos modulos Maven |
| Spring Boot 4.2 | API REST, JPA, scheduling, Kafka e Mail |
| Maven Wrapper | Build multi-modulo |
| PostgreSQL 17 | Persistencia e transactional outbox |
| Apache Kafka 3.9 | Transporte assincrono dos eventos |
| Flyway | Migracoes do banco |
| Docker Compose | Ambiente local completo |
| Mailpit | Servidor SMTP e caixa de entrada local |
| Kafka UI | Inspecao de topicos, retry e DLT |

As imagens Docker usam Eclipse Temurin 25 para build e runtime; o bytecode e a configuracao Maven continuam definidos para Java 21.

## Arquitetura

```text
Cliente
  |
  | POST / PATCH / GET
  v
order-service -> PostgreSQL
  |                    |
  | mesma transacao    | communication_message
  |                    | outbox_events
  v
outbox-relay-service -> Kafka -> notification-service
                                      |
                                      +-> Email: JavaMailSender / Mailpit
                                      +-> SMS: gateway local (log)
                                      +-> Webhooks: RestClient
```

### Modulos

| Modulo | Responsabilidade |
|---|---|
| `common` | DTOs TMF681, enums, eventos Kafka e contratos compartilhados |
| `order-service` | API REST, validacao, persistencia, Flyway, idempotencia e outbox |
| `outbox-relay-service` | Worker de polling, lock SKIP LOCKED e publicacao no Kafka |
| `notification-service` | Consumer, retries, DLT, dispatch por canal e webhooks |

### Fluxo de uma mensagem

1. `order-service` valida o payload e verifica a chave de idempotencia.
2. Na mesma transacao, grava `communication_message` no estado `initial` e o evento em `outbox_events` como `PENDING`.
3. `outbox-relay-service` consulta eventos vencidos com `FOR UPDATE SKIP LOCKED`, publica no topico `tmf681.communication.dispatch` e marca o evento como `PUBLISHED`.
4. `notification-service` consome o evento e muda o estado para `inProgress`.
5. O dispatcher envia por e-mail ou registra o SMS no log.
6. Em caso de sucesso, o estado vira `completed`; depois das tentativas configuradas, falhas vao para `FAILED` no DLT.

Falhas no envio do webhook nao mudam o estado da comunicacao e sao registradas nos logs.

## Execucao com Docker Compose

Pre-requisitos:

- Docker Desktop ou Docker Engine;
- Docker Compose;
- portas locais `5432`, `8080`, `8081`, `8082`, `8025`, `1025`, `8090` e `9092` livres.

Na raiz do repositorio:

```bash
docker compose up -d --build
```

Acompanhe os logs:

```bash
docker compose logs -f order-service outbox-relay-service notification-service
```

Encerrar e remover os containers:

```bash
docker compose down
```

Para apagar tambem os dados persistidos do PostgreSQL:

```bash
docker compose down -v
```

## Interfaces locais

| Recurso | Endereco |
|---|---|
| CommunicationMessage API | `http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage` |
| Hub de webhooks | `http://localhost:8080/tmf-api/communicationManagement/v4/hub` |
| Outbox relay actuator | `http://localhost:8081/actuator/health` |
| Notification service | `http://localhost:8082` |
| Mailpit | `http://localhost:8025` |
| Kafka UI | `http://localhost:8090` |
| Kafka | `localhost:9092` |
| PostgreSQL | `localhost:5432` |

O notification-service nao expõe atualmente um endpoint REST proprio; a porta host `8082` aponta para o seu servico Spring.

## API

Base TMF681:

```text
/tmf-api/communicationManagement/v4
```

### Criar e enviar uma comunicacao

```http
POST /communicationMessage
Content-Type: application/json
Idempotency-Key: welcome-001
```

Exemplo de e-mail:

```bash
curl -X POST "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage" ^
  -H "Content-Type: application/json" ^
  -H "Idempotency-Key: welcome-001" ^
  -d "{\"description\":\"Boas-vindas\",\"messageType\":\"email\",\"priority\":\"1\",\"subject\":\"Bem-vindo\",\"content\":\"Seu cadastro foi ativado.\",\"sender\":{\"id\":\"system\",\"name\":\"Plataforma\",\"email\":\"no-reply@communication.local\"},\"receiver\":[{\"id\":\"customer-101\",\"name\":\"Davidson\",\"email\":\"davidson@example.com\"}],\"characteristic\":[{\"name\":\"campaign\",\"value\":\"onboarding\"}]}"
```

Exemplo de SMS:

```bash
curl -X POST "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage" ^
  -H "Content-Type: application/json" ^
  -H "Idempotency-Key: sms-001" ^
  -d "{\"messageType\":\"sms\",\"content\":\"Seu codigo e 123456\",\"receiver\":[{\"id\":\"customer-101\",\"phoneNumber\":\"+5582999990000\"}]}"
```

Validacoes:

- `messageType` deve ser `email` ou `sms`;
- `content` e obrigatorio;
- e-mail exige `subject` e destinatarios com `email`;
- SMS exige telefone no formato E.164, por exemplo `+5582999990000`;
- `Idempotency-Key` e opcional, mas recomendada; uma chave ja usada retorna o recurso original.
- `scheduledSendTime` aceita uma data/hora ISO 8601 com offset, por exemplo `2026-12-20T15:30:00-03:00`.

### Listar e filtrar

```bash
curl "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage?state=initial&messageType=email&offset=0&limit=20"
```

Filtros suportados:

- `state`: `initial`, `inProgress`, `completed`, `failed`, `cancelled`;
- `messageType`: `email`, `sms`;
- `priority`;
- `offset` e `limit` (limite aceito entre `1` e `100`);
- `fields`: selecao parcial de campos TMF681, por exemplo `fields=id,state,content`.

A resposta inclui os headers:

- `X-Total-Count`;
- `X-Result-Count`.

### Consultar por ID

```bash
curl "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}"
```

O parametro opcional `fields` pode ser usado na consulta individual.

### Atualizar ou cancelar

Alterar descricao ou reagendar:

```bash
curl -X PATCH "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}" ^
  -H "Content-Type: application/merge-patch+json" ^
  -d "{\"scheduledSendTime\":\"2026-12-21T10:00:00-03:00\",\"description\":\"Nova descricao\"}"
```

Cancelar:

```bash
curl -X PATCH "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}" ^
  -H "Content-Type: application/merge-patch+json" ^
  -d "{\"state\":\"cancelled\"}"
```

Somente mensagens em `initial` podem ser reagendadas ou canceladas. Depois da captura pelo relay, o evento pendente nao pode mais ser alterado.

### Estados

| Estado | Significado |
|---|---|
| `initial` | Criada e aguardando ou reagendada |
| `inProgress` | Capturada pelo consumer e em despacho |
| `completed` | E-mail/SMS processado com sucesso |
| `failed` | Falhas esgotadas e evento enviado ao DLT |
| `cancelled` | Cancelada antes do envio |

## Webhooks

### Registrar listener

```bash
curl -X POST "http://localhost:8080/tmf-api/communicationManagement/v4/hub" ^
  -H "Content-Type: application/json" ^
  -d "{\"callback\":\"https://seu-servico.example.com/events\",\"query\":\"state=completed\"}"
```

Campos:

- `callback`: URL que recebera `POST`;
- `query`: filtro simples. Atualmente suporta `state=<estado>`; estados JSON como `inProgress` e nomes enum como `IN_PROGRESS` sao aceitos.

Resposta `201 Created` inclui `id`, `callback` e `query`.

### Remover listener

```bash
curl -X DELETE "http://localhost:8080/tmf-api/communicationManagement/v4/hub/{subscriptionId}"
```

Os eventos enviados possuem o tipo `CommunicationMessageStateChangeEvent` e sao publicados no formato TMF681 usado por `Tmf681StateChangeEvent`.

## Outbox, Kafka e retries

Configuracoes principais em `outbox-relay-service/src/main/resources/application.yaml`:

| Propriedade | Padrao |
|---|---|
| `app.outbox.topic` | `tmf681.communication.dispatch` |
| `app.outbox.batch-size` | `50` |
| `app.outbox.max-retries` | `5` |
| `app.outbox.polling-delay-ms` | `1000` |

A configuracao do producer usa acknowledgements `all` e idempotencia habilitada.

No consumer, `@RetryableTopic` esta configurado para:

- 4 tentativas no total;
- backoff inicial de 2 segundos;
- multiplicador 2;
- delay maximo de 10 segundos;
- topicos retry gerados pelo Spring Kafka;
- topico DLT `tmf681.communication.dispatch.DLT`.

## Testar resiliencia

1. Verifique o log da notificacao ou envie uma mensagem de e-mail.
2. Pare o Mailpit:

```bash
docker compose stop mailpit
```

3. Envie uma mensagem com uma nova `Idempotency-Key`.
4. Observe no Kafka UI os topicos de retry e o DLT.
5. Reinicie o Mailpit:

```bash
docker compose start mailpit
```

## Desenvolver e testar localmente

Na raiz:

```bash
./mvnw test
./mvnw clean package
```

No Windows, use `mvnw.cmd`:

```bat
mvnw.cmd test
mvnw.cmd clean package
```

Os testes atuais verificam o contexto de inicializacao dos modulos. O projeto ainda nao possui Testcontainers nem suite ponta a ponta automatizada.

## Configuracao local

Os defaults podem ser sobrescritos por variaveis de ambiente:

| Servico | Variaveis |
|---|---|
| Todos | `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` |
| Relay | `SPRING_KAFKA_BOOTSTRAP_SERVERS` |
| Notification | `SPRING_KAFKA_BOOTSTRAP_SERVERS`, `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` |

Cada modulo possui virtual threads habilitadas em `spring.threads.virtual.enabled=true`.

## Limites e proximos passos

Recursos implementados:

- POST, GET por ID e GET de lista;
- PATCH para descricao, reagendamento e cancelamento;
- registro e remocao de assinaturas de webhook;
- filtro por estado, tipo, prioridade e paginacao;
- e-mail real via SMTP e SMS como gateway simulado por log;
- transactional outbox, retries, DLT e webhooks.

Nao implementados ou nao incluidos no ambiente atual:

- SpringDoc/Swagger UI;
- autenticacao e autorizacao;
- gateway SMS externo;
- cancelamento de webhook por inatividade;
- persistencia do payload de falha do dispatcher;
- testes de integracao com PostgreSQL e Kafka via Testcontainers.
