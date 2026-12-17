# TMF681 Communication Platform

Plataforma distribuída em Java/Spring para criar, agendar, despachar, cancelar e acompanhar comunicações conforme a especificação TM Forum TMF681 (Communication Management).

O projeto separa a API e a escrita no banco do processamento assíncrono com Kafka. Isso permite:

- escrita atômica entre a mensagem e os eventos transactional outbox;
- entrega confiável de eventos ao Kafka;
- retries não bloqueantes e mensagem final em DLT;
- despachos independentes por canal (incluindo anexos Base64/URL para e-mail);
- idempotencia na criação de mensagens;
- notificações de criação, mudança de estado e remoção por webhooks (`/hub`);
- escalonamento horizontal do relay com PostgreSQL `FOR UPDATE SKIP LOCKED`.

## Stack

| Tecnologia | Uso |
|---|---|
| Java 21 | Versão definida nos módulos Maven |
| Spring Boot 4.2 | API REST, JPA, scheduling, Kafka e Mail (`MimeMessageHelper`) |
| SpringDoc OpenAPI 3 | Documentação interativa Swagger UI no `order-service` |
| Maven Wrapper | Build multi-módulo |
| PostgreSQL 17 | Persistência e transactional outbox |
| Apache Kafka 3.9 | Transporte assíncrono dos eventos |
| Testcontainers | PostgreSQL isolado nos testes de integração |
| Flyway | Migrações do banco |
| Docker Compose | Ambiente local completo |
| Mailpit | Servidor SMTP e caixa de entrada local |
| MockServer | Gateway HTTP mock para SMS |
| Kafka UI | Inspeção de tópicos, retry e DLT |

As imagens Docker usam Eclipse Temurin 25 para build e runtime; o bytecode e a configuração Maven continuam definidos para Java 21.

## Arquitetura

```text
Cliente
  |
  | POST / PATCH / GET / DELETE
  v
order-service -> PostgreSQL
  |                    |
  | mesma transacao    | communication_message
  |                    | outbox_events
  v
outbox-relay-service -> Kafka -> notification-service
                                      |
                                      +-> Email: JavaMailSender (MimeMessage) / Mailpit
                                      +-> SMS: gateway HTTP mock (MockServer)
                                      +-> Webhooks (/hub): RestClient

```

### Módulos

| Módulo | Responsabilidade |
| --- | --- |
| `common` | DTOs TMF681 (`AttachmentRefOrValue`, `PatchRequest`), enums, eventos Kafka e contratos compartilhados |
| `order-service` | API REST, Swagger UI, validação, persistência, Flyway, idempotência e outbox |
| `outbox-relay-service` | Worker de polling, lock `SKIP LOCKED` e publicação no Kafka |
| `notification-service` | Consumer, retries, DLT, dispatch por canal com anexos, clientes de gateway e webhooks `/hub` |

### Fluxo de uma mensagem

1. `order-service` valida o payload (incluindo `List<@Valid ...>`) e verifica a chave de idempotência.
2. Na mesma transação, grava `communication_message` no estado `initial` e cria dois registros em `outbox_events` como `PENDING`:
* `CommunicationMessageCreateEvent` (disponível imediatamente para notificar o `/hub`);
* `CommunicationDispatchCommand` (disponível imediatamente ou em `scheduledSendTime`).


3. `outbox-relay-service` consulta eventos vencidos (`available_at <= NOW()`) com `FOR UPDATE SKIP LOCKED`, publica no tópico `tmf681.communication.dispatch` e marca o evento como `PUBLISHED`.
4. `notification-service` consome os eventos:
* eventos de ciclo de vida (`CreateEvent` / `DeleteEvent`) disparam apenas webhooks no `/hub`;
* comandos de despacho mudam o estado para `inProgress`, enviam por SMTP ou pelo gateway HTTP de SMS e concluem em `completed`;
* e-mails podem incluir anexos Base64 ou arquivos baixados por URL.


5. Em caso de falha após esgotar as tentativas de retry, o DLT marca a comunicação como `failed` e notifica o `/hub`.

Falhas no envio do webhook não mudam o estado da comunicação e são registradas nos logs.

O registro da falha inclui o motivo e o horário. `retryCount` contabiliza reenvios acionados manualmente pelo usuário; as tentativas automáticas do Kafka não alteram esse contador.

## Execução com Docker Compose

Pré-requisitos:

* Docker Desktop ou Docker Engine;
* Docker Compose;
* portas locais `5432`, `8080`, `8081`, `8082`, `8025`, `1025`, `1080`, `8090` e `9092` livres.

Na raiz do repositório:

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

Para apagar também os dados persistidos do PostgreSQL:

```bash
docker compose down -v

```

## Interfaces locais

| Recurso | Endereço |
| --- | --- |
| Swagger UI (OpenAPI) | `http://localhost:8080/swagger-ui.html` |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` |
| CommunicationMessage API | `http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage` |
| Hub de webhooks | `http://localhost:8080/tmf-api/communicationManagement/v4/hub` |
| Outbox relay actuator | `http://localhost:8081/actuator/health` |
| Notification service | `http://localhost:8082` |
| Mailpit | `http://localhost:8025` |
| Gateway SMS mock (MockServer) | `http://localhost:1080` |
| Kafka UI | `http://localhost:8090` |
| Kafka | `localhost:9092` |
| PostgreSQL | `localhost:5432` |

O `notification-service` não expõe atualmente um endpoint REST próprio; a porta host `8082` aponta para o seu serviço Spring.

## API

Base TMF681:

```text
/tmf-api/communicationManagement/v4

```

### Criar e enviar uma comunicação

```http
POST /communicationMessage
Content-Type: application/json
Idempotency-Key: welcome-001

```

Exemplo de e-mail com anexo (`AttachmentRefOrValue` em Base64):

```bash
curl -X POST "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage" ^
  -H "Content-Type: application/json" ^
  -H "Idempotency-Key: welcome-001" ^
  -d "{\"description\":\"Boas-vindas\",\"messageType\":\"email\",\"priority\":\"1\",\"subject\":\"Bem-vindo\",\"content\":\"Seu cadastro foi ativado.\",\"sender\":{\"id\":\"system\",\"name\":\"Plataforma\",\"email\":\"no-reply@communication.local\"},\"receiver\":[{\"id\":\"customer-101\",\"name\":\"Davidson\",\"email\":\"davidson@example.com\"}],\"attachment\":[{\"name\":\"comprovante.txt\",\"mimeType\":\"text/plain\",\"content\":\"Q29tcHJvdmFudGUgVE1GNjgx\",\"@type\":\"AttachmentRefOrValue\"}],\"characteristic\":[{\"name\":\"campaign\",\"value\":\"onboarding\"}]}"

```

Exemplo de SMS:

```bash
curl -X POST "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage" ^
  -H "Content-Type: application/json" ^
  -H "Idempotency-Key: sms-001" ^
  -d "{\"messageType\":\"sms\",\"content\":\"Seu codigo e 123456\",\"receiver\":[{\"id\":\"customer-101\",\"phoneNumber\":\"+5582999990000\"}]}"

```

O SMS é enviado por HTTP ao gateway mock configurado em `APP_SMS_GATEWAY_URL`. Cada destinatário válido recebe uma requisição `POST /v1/sms/messages` com o identificador da comunicação, remetente, telefone, nome do receptor e texto.

Validações:

* `messageType` deve ser `email` ou `sms`;
* `content` é obrigatório;
* e-mail exige `subject` e destinatários com `email`;
* anexos (`attachment`) aceitam conteúdo Base64 (`content` + `mimeType`) ou referência externa (`url`);
* SMS exige telefone no formato E.164, por exemplo `+5582999990000`;
* `Idempotency-Key` é opcional, mas recomendada; uma chave já usada retorna o recurso original;
* `scheduledSendTime` aceita uma data/hora ISO 8601 com offset, por exemplo `2026-12-20T15:30:00-03:00`.

### Listar e filtrar

```bash
curl "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage?state=completed&messageType=email&fields=id,state,sendTime&offset=0&limit=20"

```

Filtros suportados:

* `state`: `initial`, `inProgress`, `completed`, `failed`, `cancelled`;
* `messageType`: `email`, `sms`;
* `priority`;
* `offset` e `limit` (limite aceito entre `1` e `100`);
* `fields`: seleção parcial de campos TMF681, por exemplo `fields=id,state,content`.

A resposta inclui os headers:

* `X-Total-Count`;
* `X-Result-Count`.

### Consultar por ID

```bash
curl "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}"

```

O parâmetro opcional `fields` pode ser usado na consulta individual, incluindo `failureReason`, `failedAt` e `retryCount`.

Quando a mensagem falha na DLT, a consulta retorna o motivo em `failureReason` e o horário em `failedAt`. `retryCount` representa somente reenvios manuais solicitados pelo usuário, não as tentativas automáticas do Kafka.

### Atualizar ou cancelar

Reprocessar manualmente uma mensagem que terminou em `failed`:

```bash
curl -X POST "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}/retry"
```

A rota retorna `202 Accepted`, muda o estado para `initial`, limpa `failureReason` e `failedAt`, incrementa `retryCount` e grava um novo `CommunicationDispatchCommand` no outbox. Somente mensagens em `failed` podem ser reprocessadas; os retries automáticos do Kafka não incrementam esse contador.

Alterar descrição ou reagendar:

```bash
curl -X PATCH "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}" ^
  -H "Content-Type: application/merge-patch+json" ^
  -d "{\"scheduledSendTime\":\"2026-12-21T10:00:00-03:00\",\"description\":\"Nova descricao\"}"

```

Cancelar antes do envio:

```bash
curl -X PATCH "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}" ^
  -H "Content-Type: application/merge-patch+json" ^
  -d "{\"state\":\"cancelled\"}"

```

Somente mensagens em `initial` podem ser reagendadas ou canceladas. Depois da captura pelo relay, o evento pendente não pode mais ser alterado.

### Excluir mensagem finalizada

```bash
curl -X DELETE "http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}"

```

Remove fisicamente registros que já encerraram o ciclo de vida (`completed`, `failed` ou `cancelled`) retornando `204 No Content` e disparando `CommunicationMessageDeleteEvent` no `/hub`. Tentar excluir uma mensagem ainda em `initial` ou `inProgress` retorna `409 Conflict`.

### Estados

| Estado | Significado |
| --- | --- |
| `initial` | Criada e aguardando ou reagendada |
| `inProgress` | Capturada pelo consumer e em despacho |
| `completed` | E-mail/SMS processado com sucesso |
| `failed` | Falhas esgotadas e evento enviado ao DLT |
| `cancelled` | Cancelada antes do envio |

## Webhooks (`/hub`)

### Registrar listener

```bash
curl -X POST "http://localhost:8080/tmf-api/communicationManagement/v4/hub" ^
  -H "Content-Type: application/json" ^
  -d "{\"callback\":\"https://seu-servico.example.com/events\",\"query\":\"state=completed\"}"

```

Campos:

* `callback`: URL que receberá `POST`;
* `query`: filtro simples. Suporta `state=<estado>`, `eventType=<tipo>` ou ambos combinados com `&` (ex.: `eventType=CommunicationMessageCreateEvent` ou `state=completed&eventType=CommunicationMessageStateChangeEvent`).

Tipos de eventos publicados no `/hub`:

* `CommunicationMessageCreateEvent`: disparado no `POST` da mensagem;
* `CommunicationMessageStateChangeEvent`: disparado nas transições `inProgress`, `completed`, `failed` e `cancelled`;
* `CommunicationMessageDeleteEvent`: disparado no `DELETE` de uma mensagem finalizada.

O webhook de transição para `state=failed` inclui `failureReason`, `failedAt` e `retryCount`; o contador é reservado a reenvios manuais e não inclui retries automáticos do Kafka.

Resposta `201 Created` inclui `id`, `callback` e `query`.

### Remover listener

```bash
curl -X DELETE "http://localhost:8080/tmf-api/communicationManagement/v4/hub/{subscriptionId}"

```

## Outbox, Kafka e retries

Configurações principais em `outbox-relay-service/src/main/resources/application.yaml`:

| Propriedade | Padrão |
| --- | --- |
| `app.outbox.topic` | `tmf681.communication.dispatch` |
| `app.outbox.batch-size` | `50` |
| `app.outbox.max-retries` | `5` |
| `app.outbox.polling-delay-ms` | `1000` |

A configuração do producer usa acknowledgements `all` e idempotência habilitada.

No consumer, `@RetryableTopic` está configurado para:

* 4 tentativas no total;
* backoff inicial de 2 segundos;
* multiplicador 2;
* delay máximo de 10 segundos;
* tópicos retry gerados pelo Spring Kafka;
* tópico DLT `tmf681.communication.dispatch.DLT`.

## Testar resiliência

1. Verifique o log da notificação ou envie uma mensagem de e-mail.
2. Pare o Mailpit:

```bash
docker compose stop mailpit

```

3. Envie uma mensagem com uma nova `Idempotency-Key`.
4. Observe no Kafka UI os tópicos de retry e o DLT.
5. Reinicie o Mailpit:

```bash
docker compose start mailpit

```

Para testar o gateway SMS, pare o MockServer com `docker compose stop sms-gateway`, envie uma mensagem SMS e observe o retry/DLT. Depois execute `docker compose start sms-gateway` para restaurar o serviço.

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

O teste `CommunicationMessageIntegrationTest`, no módulo `order-service`, usa PostgreSQL 17 em um container Testcontainers e cobre:

* criação de comunicação com idempotência e gravação de dois eventos `PENDING` no outbox;
* agendamento/cancelamento, exclusão apenas após o encerramento e retorno `404` após a remoção;
* seleção parcial de campos e headers de paginação `X-Total-Count` e `X-Result-Count`;
* validação de payload por canal e registro/remoção de assinaturas no `/hub`;
* leitura via API dos metadados de falha e retry manual de mensagens `failed`.

A suite também inclui testes unitários para `ChannelValidator`, `CommunicationOrderService`, `OutboxPollingRelay`, dispatchers de e-mail/SMS e tratamento de falhas no DLT, incluindo a preservação do contador de reenvios manuais no webhook.

Os testes exigem Docker disponível e em execução. Para executar apenas os testes de integração do `order-service`:

```bash
./mvnw -pl order-service -am test
```

No Windows:

```bat
mvnw.cmd -pl order-service -am test
```

Executar as suites dos demais módulos:

```bash
./mvnw -pl outbox-relay-service -am test
./mvnw -pl notification-service -am test
```

Os módulos `outbox-relay-service` e `notification-service` também possuem testes unitários e testes de contexto Spring. Há smoke test Docker Compose ponta a ponta para o fluxo Kafka, relay e SMS; o projeto ainda não possui uma suite Kafka Testcontainers automatizada por classe de integração.

## Configuração local

Os defaults podem ser sobrescritos por variáveis de ambiente:

| Serviço | Variáveis |
| --- | --- |
| Todos | `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` |
| Relay | `SPRING_KAFKA_BOOTSTRAP_SERVERS` |
| Notification | `SPRING_KAFKA_BOOTSTRAP_SERVERS`, `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `APP_EMAIL_PROVIDER`, `APP_EMAIL_DEFAULT_FROM`, `APP_SMS_PROVIDER`, `APP_SMS_GATEWAY_URL`, `APP_SMS_SENDER_ID` |

Os provedores padrão são `smtp` para e-mail e `mock` para SMS. Os nomes dos clientes podem ser trocados via `APP_EMAIL_PROVIDER` e `APP_SMS_PROVIDER` sem alterar os dispatchers.

Cada módulo possui virtual threads habilitadas em `spring.threads.virtual.enabled=true`.

## Limites e próximos passos

Recursos implementados:

* POST, GET por ID, GET de lista, retry manual de mensagens `failed` e DELETE (`204 No Content`);
* PATCH para descrição, reagendamento (`scheduledSendTime`) e cancelamento (`cancelled`);
* anexos `AttachmentRefOrValue` (Base64 e URL externa) no envio de e-mails;
* registro e remoção de assinaturas de webhook (`/hub`) com eventos `Create`, `StateChange` e `Delete`;
* filtro por estado, tipo, prioridade, seleção parcial (`fields`) e paginação (`offset`/`limit`);
* documentação interativa via SpringDoc / Swagger UI;
* e-mail real via SMTP com suporte a anexos;
* SMS enviado por HTTP ao gateway mock do MockServer, configurável por `APP_SMS_GATEWAY_URL`;
* clientes de disparo isolados por interfaces (`EmailGatewayClient` e `SmsGatewayClient`);
* transactional outbox, retries, DLT com persistência do motivo/horário da falha e webhooks.
* testes de integração do `order-service` com PostgreSQL via Testcontainers.

Não implementados ou não incluídos no ambiente atual:

* autenticação e autorização (OAuth2 / JWT);
* suite ponta a ponta automatizada com todos os serviços e Kafka.
