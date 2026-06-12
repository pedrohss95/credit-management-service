# Microserviço de Gestão de Créditos de Parceiros

Microserviço responsável pela gestão de créditos de parceiros em uma plataforma B2B. Expõe uma API
REST para consultar saldo, adicionar e consumir créditos e consultar o histórico de transações, com
**idempotência**, **reconciliação de transações pendentes**, **notificações** a um sistema externo
(mensageria simulada), **cache** de saldo e **mecanismos de retry**.

O sistema foi projetado para **alta concorrência**: o saldo de um parceiro nunca pode ficar negativo
nem ser corrompido por requisições simultâneas, graças a um débito atômico garantido pelo banco e a
lock pessimista no processamento de cada transação.

---

## Stack tecnológica

| Aspecto              | Escolha                                                       |
|----------------------|---------------------------------------------------------------|
| Linguagem            | Kotlin                                                        |
| Framework            | Spring Boot 3.3 (Web, Data JPA, Validation, Cache, Actuator)  |
| Banco de dados       | PostgreSQL 16                                                 |
| Migrations           | Flyway                                                       |
| Cache                | Caffeine (Spring Cache)                                       |
| Retry                | Spring Retry                                                  |
| Documentação da API  | springdoc-openapi (Swagger UI)                              |
| Testes               | JUnit 5, MockK, springmockk, AssertJ, Testcontainers        |
| Build                | Gradle (Kotlin DSL, com wrapper)                            |
| Empacotamento        | Docker + docker-compose                                     |

### Por que PostgreSQL?

O saldo é um dado crítico sob concorrência. Um banco relacional dá transações ACID e permite empurrar
a validação de saldo *para dentro do banco* como uma única instrução atômica — a forma mais confiável
de garantir que débitos concorrentes nunca deixem o saldo negativo. (Veja [Concorrência](#concorrência--race-conditions).)

---

## Executando o projeto (um único comando)

**Pré-requisitos:** Docker e Docker Compose.

```bash
docker compose up --build
```

Esse comando constrói a imagem da aplicação, sobe o PostgreSQL, aguarda ele ficar saudável, executa
as migrations automaticamente e inicia a API.

Com tudo no ar:

- **URL base da API:** http://localhost:8080
- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **Especificação OpenAPI:** http://localhost:8080/v3/api-docs
- **Health check:** http://localhost:8080/actuator/health

Para parar e remover tudo (incluindo o volume do banco):

```bash
docker compose down -v
```

Dois parceiros de exemplo são inseridos na primeira inicialização:

| ID do parceiro                         | Nome                  | Saldo inicial |
|----------------------------------------|-----------------------|---------------|
| `11111111-1111-1111-1111-111111111111` | Acme Distribution Ltd | 50000.00      |
| `22222222-2222-2222-2222-222222222222` | Globex Trading        | 0.00          |

---

## Começando rápido

```bash
# 1. Adicionar créditos (o header Idempotency-Key torna a chamada segura para retry)
curl -s -X POST http://localhost:8080/api/v1/partners/11111111-1111-1111-1111-111111111111/credits \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: credit-0001' \
  -d '{ "amount": 5000.00, "reason": "Top-up mensal" }'

# 2. Consultar o saldo
curl -s http://localhost:8080/api/v1/partners/11111111-1111-1111-1111-111111111111/balance

# 3. Consumir créditos (valida o saldo)
curl -s -X POST http://localhost:8080/api/v1/partners/11111111-1111-1111-1111-111111111111/debits \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: debit-0001' \
  -d '{ "amount": 1200.00, "reason": "Relatório de vendas #4821" }'

# 4. Ver o histórico de transações
curl -s http://localhost:8080/api/v1/partners/11111111-1111-1111-1111-111111111111/transactions
```

Mais requisições prontas estão em [`api-examples.http`](./api-examples.http).

---

## Referência da API

Caminho base: `/api/v1`

| Método | Caminho                                  | Descrição                                                        |
|--------|------------------------------------------|------------------------------------------------------------------|
| POST   | `/partners`                              | Cadastra um parceiro.                                            |
| GET    | `/partners/{id}`                         | Consulta um parceiro.                                           |
| GET    | `/partners/{id}/balance`                 | **Consulta o saldo** de créditos (cacheado).                    |
| POST   | `/partners/{id}/credits`                 | **Adiciona créditos** (header `Idempotency-Key` obrigatório).   |
| POST   | `/partners/{id}/debits`                  | **Consome créditos** com validação de saldo (idempotente).      |
| GET    | `/partners/{id}/transactions`            | **Histórico de transações** (paginado, filtro opcional `status`).|
| GET    | `/transactions/{id}`                     | Consulta uma transação (ex.: para acompanhar uma pendente).     |
| POST   | `/admin/reconciliation/run`              | Dispara a **reconciliação** de pendentes sob demanda.           |

### Modelo da transação

Cada transação possui: `id` único, `type` (`CREDIT`/`DEBIT`), `amount`, `partnerId`, `reason`,
`status` (`PENDING`/`COMPLETED`/`FAILED`), `idempotencyKey`, `failureReason` (quando falha),
`createdAt` e `updatedAt`.

### Idempotência

As operações de crédito e débito exigem o header **`Idempotency-Key`**. Uma chave já vista sempre
retorna a **mesma** transação, sem aplicar o movimento de novo. A garantia é dupla: verificação
prévia da chave **e** uma *constraint* única no banco — então, mesmo em uma corrida entre duas
requisições idênticas simultâneas, apenas uma transação é criada (a outra detecta o conflito e
retorna a vencedora).

### Formato de erro

Erros seguem RFC 7807 (`application/problem+json`):

| Situação                          | Status HTTP |
|-----------------------------------|-------------|
| Erro de validação / header ausente| 400         |
| Parceiro / transação não encontrado| 404        |
| Saldo insuficiente                | 422         |

---

## Concorrência & race conditions

O requisito central é tratado na camada de dados, em duas camadas que se complementam:

1. **Débito atômico e condicional.** Consumir crédito executa um único `UPDATE`:

   ```sql
   UPDATE partners
      SET balance = balance - :amount
    WHERE id = :id
      AND balance >= :amount;
   ```

   A verificação e o débito são uma só instrução, então o banco serializa débitos concorrentes na
   mesma linha e o **saldo nunca fica negativo**. Se a condição falhar, zero linhas são atualizadas e
   a transação é marcada como `FAILED` (e o débito síncrono responde `422`). Comprovado pelo teste
   [`ConcurrencyIT`](./src/test/kotlin/com/creditmanagement/integration/ConcurrencyIT.kt) (20 débitos
   concorrentes sobre um saldo que comporta 10 → exatamente 10 têm sucesso, saldo final zero).

2. **Lock pessimista + guarda de status no processamento.** Cada transação é carregada com
   `SELECT ... FOR UPDATE` e tem o status reverificado antes de aplicar o movimento. Isso garante que
   o caminho normal e o job de reconciliação **nunca** apliquem a mesma transação duas vezes — o que
   também torna o processamento idempotente e seguro para retry.

3. **Optimistic locking** (`@Version`) em parceiros e transações como rede de segurança para
   quaisquer escritas fora do caminho atômico.

---

## Reconciliação de transações pendentes

Transações são criadas em `PENDING` e processadas em uma transação **separada** da criação. Se o
processamento for interrompido (ex.: a instância cai, ou um erro transitório esgota os retries), a
transação **permanece `PENDING`** em vez de ser perdida.

Um processo de reconciliação resolve esses casos:

- **Agendado:** [`ReconciliationScheduler`](./src/main/kotlin/com/creditmanagement/service/ReconciliationScheduler.kt)
  roda periodicamente (`fixedDelay` configurável), buscando transações pendentes além de um período
  de carência e levando cada uma a um estado terminal pelo processador (idempotente).
- **Sob demanda:** `POST /api/v1/admin/reconciliation/run` para operação/testes, retornando um resumo
  (`scanned`, `completed`, `failed`, `stillPending`).

Comprovado por [`ReconciliationIT`](./src/test/kotlin/com/creditmanagement/integration/ReconciliationIT.kt),
que simula uma transação presa em `PENDING` e verifica que a reconciliação a conclui e aplica o saldo.

---

## Retry & tratamento de erros

- **Processamento de transação:** anotado com `@Retryable` para falhas transitórias de infraestrutura
  (conflitos de lock/serialização). Cada tentativa roda em uma transação nova; esgotados os retries,
  a transação é deixada `PENDING` para a reconciliação (`@Recover`).
- **Notificação:** o publisher é `@Retryable` com backoff exponencial e *dead-letter* (`@Recover`) —
  uma falha de mensageria nunca bloqueia nem perde o processamento da transação.
- **Erros de negócio** (saldo insuficiente, recurso inexistente) são mapeados para respostas HTTP
  claras por um `@RestControllerAdvice` central.

---

## Cache

O saldo é um dado de leitura quente. `GET /balance` é servido por um cache **Caffeine**
(`@Cacheable`), com **invalidação explícita** sempre que o saldo muda (no processamento da
transação) e um TTL curto como rede de segurança. Isso reduz a carga no banco em cenários de leitura
intensa sem servir saldo desatualizado após um movimento.

---

## Notificações

Ao processar uma transação **significativa** (valor ≥ um limite configurável), um evento é publicado
e entregue de forma **assíncrona e pós-commit** ao `NotificationPublisher`. A implementação incluída
simula a integração de mensageria via log estruturado; trocar por um broker real (Kafka, RabbitMQ,
SNS) é uma mudança de uma única classe, pois tudo depende da interface.

---

## Arquitetura

Design em camadas seguindo SOLID:

```
web (controllers, DTOs, tratamento de erros)
            │
            ▼
service (casos de uso — interfaces + impl, commands, reconciliação, processador com retry)
            │
            ▼
domain (entidades, enums, exceções)
            │
repository (Spring Data JPA — saldo atômico, lock pessimista)  ──▶  PostgreSQL
            ▲
notification (evento, listener assíncrono, publisher com retry)
```

- **Responsabilidade Única:** processamento (`TransactionApplier`), retry (`TransactionProcessor`),
  orquestração (`TransactionService`), reconciliação e agendamento são classes distintas.
- **Inversão de Dependência:** serviços e `NotificationPublisher` são interfaces; as camadas
  superiores dependem de abstrações.
- A separação entre **retry** (fora da transação) e **aplicação** (`@Transactional`) é proposital:
  garante que cada tentativa rode em uma transação nova.

### Estrutura do projeto

```
src/main/kotlin/com/creditmanagement
├── domain            # Partner, Transaction, TransactionType/Status, exceções
├── repository        # Repositórios Spring Data JPA (saldo atômico, lock pessimista)
├── service           # Interfaces, commands, reconciliação, scheduler
│   └── impl          # TransactionApplier, TransactionProcessor, TransactionService, ...
├── notification      # Evento, listener assíncrono, publisher (com retry) simulado
├── web               # Controllers, DTOs, tratamento global de exceções
└── config            # Cache, async, OpenAPI, propriedades
src/main/resources
├── application.yml
└── db/migration      # Migrations Flyway (schema + dados de exemplo)
src/test/kotlin/...   # Testes unitários (*Test, MockK) e de integração (*IT, Testcontainers)
```

---

## Testes

```bash
# Testes unitários (não requer Docker)
./gradlew test

# Testes de integração (Testcontainers sobe um PostgreSQL → requer um daemon Docker ativo)
./gradlew integrationTest
```

- **Unitários** (`*Test`, MockK): regras de saldo/idempotência (`TransactionApplier`), orquestração e
  idempotência (`TransactionService`), reconciliação e o domínio.
- **Integração** (`*IT`, Testcontainers): fluxo HTTP completo (crédito/débito/saldo/histórico),
  idempotência ponta a ponta, rejeição de saldo insuficiente, a **garantia de concorrência** e a
  **reconciliação** de uma transação presa em `PENDING`.

---

## Configuração

Tudo tem padrões razoáveis, sobrescrevíveis por variáveis de ambiente:

| Variável                          | Padrão                                       | Descrição                                  |
|-----------------------------------|----------------------------------------------|--------------------------------------------|
| `SPRING_DATASOURCE_URL`           | `jdbc:postgresql://localhost:5432/credits`   | URL JDBC                                    |
| `SPRING_DATASOURCE_USERNAME`      | `credits`                                     | Usuário do banco                            |
| `SPRING_DATASOURCE_PASSWORD`      | `credits`                                     | Senha do banco                             |
| `SERVER_PORT`                     | `8080`                                        | Porta HTTP                                  |
| `DB_POOL_MAX_SIZE`                | `30`                                          | Tamanho máximo do pool Hikari               |
| `SIGNIFICANT_AMOUNT_THRESHOLD`    | `10000`                                       | Valor a partir do qual notifica o externo   |
| `RECONCILIATION_PENDING_FOR_SECONDS` | `30`                                       | Idade mínima de uma pendente para reconciliar |
| `RECONCILIATION_FIXED_DELAY_MS`   | `60000`                                       | Cadência do job de reconciliação            |
