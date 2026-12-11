# TMF681 Communication Management Platform

Plataforma distribuída e resiliente para gerenciamento e disparo assíncrono de comunicações (E-mail e SMS), construída em **Java 25+ / Spring Boot 4.2** seguindo a especificação aberta **TMForum TMF681 (Communication Management API v4)**.

---

## Visão Geral da Arquitetura

O sistema separa a ingestão síncrona da API REST do despacho assíncrono para canais externos, garantindo **entrega *at-least-once* sem perda de eventos**, **idempotência ponta a ponta** e **alta vazão sem bloqueio de fila** (*Head-of-Line Blocking*).

### Fluxo de Dados

1. **Ingestão (`order-service`):** Recebe `POST /communicationMessage` com `Idempotency-Key`, valida o contrato TMF681 e persiste na mesma transação ACID (`@Transactional`) o registro em `communication_message` (`state = initial`) e o evento em `outbox_events` (`status = PENDING`).
2. **Publicação Confiável (`outbox-relay-service`):** Worker agendado com **Virtual Threads** que consulta lotes pendentes usando `FOR UPDATE SKIP LOCKED` no PostgreSQL (permitindo escalabilidade horizontal sem concorrência entre réplicas) e publica no tópico Kafka `tmf681.communication.dispatch`.
3. **Despacho e Resiliência (`notification-service`):** Consome os eventos com **Non-Blocking Retries** (`@RetryableTopic`), seleciona o canal via **Strategy Pattern** (`EmailChannelDispatcher` / `SmsChannelDispatcher`), atualiza a máquina de estados TMF681 (`initial` → `inProgress` → `completed` / `failed`) e dispara callbacks HTTP `POST` para assinantes cadastrados no recurso `/hub`.

---

## Estrutura do Projeto (Multi-Módulo Maven)

```text
communication-platform/
├── common/                  # Contratos públicos TMF681 (DTOs, Enums, Eventos Kafka)
├── order-service/           # API REST TMF681 (/communicationMessage, /hub), Flyway e Outbox Writer
├── outbox-relay-service/    # Worker de polling com SKIP LOCKED e produtor Kafka
├── notification-service/    # Consumidor Kafka, Strategy de canais, @RetryableTopic, DLT e Webhooks
├── Dockerfile               # Build multi-stage parametrizado por módulo
└── docker-compose.yml       # Orquestração completa (Apps, PostgreSQL 17, Kafka 3.9, Kafka UI, Mailpit)

```

---

## Padrões de Engenharia Aplicados

| Padrão / Técnica | Onde é Aplicado | Problema Resolvido |
| --- | --- | --- |
| **TMF681 Open API v4** | `common`, `order-service`, `notification-service` | Padronização de payload, ciclo de vida (`initial`, `inProgress`, `completed`, `failed`, `cancelled`) e eventos `/hub` (`CommunicationMessageStateChangeEvent`). |
| **Transactional Outbox** | `order-service` + `outbox-relay-service` | Elimina inconsistências de *Dual Write* entre o banco relacional e o broker Kafka. |
| **Concorrência Lock-Free** | `outbox-relay-service` (`SKIP LOCKED`) | Permite rodar múltiplas instâncias do relay em paralelo sem processar o mesmo registro duas vezes. |
| **Idempotência Dupla** | `order-service` (`Idempotency-Key`) e `notification-service` | Evita criação duplicada na API REST e reenvio de e-mail/SMS em caso de rebalanceamento ou reentrega do Kafka. |
| **Non-Blocking Retries + DLT** | `notification-service` (`@RetryableTopic`) | Desvia falhas transitórias para tópicos de atraso exponencial (`-retry-0`, `-retry-1`, `-retry-2` e `.DLT`) sem travar o processamento das demais mensagens da partição. |
| **Strategy Pattern** | `ChannelDispatcher` (`EMAIL`, `SMS`) | Facilita a adição de novos canais (Push, WhatsApp) sem alterar o fluxo do consumidor Kafka. |

---

## Stack Tecnológica

* **Linguagem & Runtime:** Java 25+ (com Virtual Threads habilitadas)
* **Framework:** Spring Boot 4.2, Spring Data JPA, Spring Kafka 4.2, Spring Mail, Spring RestClient
* **Banco de Dados & Migrações:** PostgreSQL 17, Flyway
* **Mensageria:** Apache Kafka 3.9 (KRaft mode — sem ZooKeeper)
* **Ferramentas de Observabilidade & Teste Local:** Kafka UI, Mailpit (servidor SMTP + Webmail local)
* **Containerização:** Docker & Docker Compose (Multi-stage build com Eclipse Temurin Alpine)

---

## Como Executar o Projeto

### Pré-requisitos

* Docker e Docker Compose instalados
* Portas livres: `5432` (PostgreSQL), `8025`/`1025` (Mailpit), `8080` (`order-service`), `8081` (`outbox-relay-service`), `8082` (`notification-service`), `8090` (Kafka UI) e `9092` (Kafka)

### Subindo Toda a Stack com Docker Compose

Na raiz do repositório, execute:

```bash
docker compose up -d --build

```

Acompanhe os logs dos microsserviços:

```bash
docker compose logs -f order-service outbox-relay-service notification-service

```

### Interfaces Web Disponíveis

* **API TMF681 (`order-service`):** `http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage`
* **Health Check (`outbox-relay-service`):** `http://localhost:8081/actuator/health`
* **Mailpit (Caixa de Entrada de E-mails):** `http://localhost:8025`
* **Kafka UI (Tópicos, Retry e DLT):** `http://localhost:8090`

---

## Guia Rápido de Uso da API (TMF681)

### 1. Registrar um Listener de Webhook (`/hub`)

Inscreva uma URL externa (ex.: `[https://webhook.site](https://webhook.site)`) para receber notificações `CommunicationMessageStateChangeEvent`:

```bash
curl -X POST http://localhost:8080/tmf-api/communicationManagement/v4/hub \
  -H "Content-Type: application/json" \
  -d '{
    "callback": "https://webhook.site/seu-endpoint-aqui",
    "query": "state=completed"
  }'

```

### 2. Solicitar Envio de E-mail (`POST /communicationMessage`)

```bash
curl -X POST http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: msg-welcome-001" \
  -d '{
    "description": "Boas-vindas ao novo cliente",
    "messageType": "email",
    "priority": "1",
    "subject": "Bem-vindo à Plataforma!",
    "content": "Olá! Seu cadastro foi ativado com sucesso.",
    "sender": {
      "id": "sys-onboarding",
      "email": "no-reply@empresa.com.br"
    },
    "receiver": [
      {
        "id": "cust-101",
        "name": "Davidson Aguiar",
        "email": "davidson@email.com"
      }
    ]
  }'

```

**Resposta (`201 Created`):** Retorna imediatamente o recurso com `"state": "initial"`. Em poucos instantes, o e-mail aparecerá no **Mailpit** (`http://localhost:8025`) e o status passará para `"completed"`.

### 3. Consultar Status da Comunicação (`GET /communicationMessage/{id}`)

```bash
curl http://localhost:8080/tmf-api/communicationManagement/v4/communicationMessage/{id}

```

### 4. Testando Resiliência (Retry Exponencial e DLT)

1. Pare o servidor SMTP simulado: `docker stop tmf681-mailpit`
2. Dispare uma nova mensagem de e-mail com uma nova `Idempotency-Key`.
3. Observe no **Kafka UI** (`http://localhost:8090`) a passagem pelos tópicos `tmf681.communication.dispatch-retry-0` (2s), `-retry-1` (4s), `-retry-2` (8s) e a chegada final em `tmf681.communication.dispatch.DLT`, enquanto o recurso assume `"state": "failed"`.
4. Restaure o Mailpit: `docker start tmf681-mailpit`

---

## Próximos Passos Planejados

* Documentação interativa via **SpringDoc OpenAPI (Swagger UI)** no `order-service`
* Suporte ao endpoint `PATCH /communicationMessage/{id}` para cancelamento de mensagens agendadas (`state = cancelled`)
* Testes de integração ponta a ponta com **Testcontainers** (PostgreSQL + Kafka)