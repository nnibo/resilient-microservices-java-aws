# Resilient Microservices — Pedidos e Pagamentos

Dois microsserviços em Java (**Orders** e **Payments**), inspirados num app de delivery, construídos para aplicar na prática padrões de **resiliência em sistemas distribuídos**. Para provocar falhas de verdade, o projeto tem um **gateway de pagamento fake** que pode ficar lento ou fora do ar. O deploy completo foi feito na **AWS**.

> A infraestrutura na AWS foi usada para a demonstração e já foi desligada.

## Arquitetura

```mermaid
flowchart LR
    Client([Cliente]) --> ALB[Application Load Balancer]
    ALB -->|/orders, /menu-items| Orders[Orders Service]
    ALB -->|/payments, /fake-gateway| Payments[Payments Service]
    Orders --> OrdersDB[(RDS PostgreSQL<br/>orders)]
    Payments --> PaymentsDB[(RDS PostgreSQL<br/>payments)]
    Orders -->|order created| Q1[[SQS order-created]]
    Q1 --> Payments
    Payments -->|payment processed| Q2[[SQS payment-processed]]
    Q2 --> Orders
    Q1 -.-> DLQ1[[DLQ]]
    Q2 -.-> DLQ2[[DLQ]]
    Payments -->|HTTP + timeout/retry/CB| Gateway[Fake Payment Gateway]
```

**Fluxo de um pedido**

1. O cliente cria o pedido no **Orders**, que salva como `PENDING` e publica um evento na fila `order-created`.
2. O **Payments** consome o evento e cobra o pedido no gateway de pagamento.
3. O resultado é publicado na fila `payment-processed`.
4. O **Orders** consome o resultado e marca o pedido como `PAID` ou `REJECTED`.

A comunicação é assíncrona: se o Payments ou o gateway estiverem com problema, o pedido não se perde. Ele fica na fila até poder ser processado.

## Padrões de resiliência

| Padrão | Onde | Como funciona |
|---|---|---|
| **Rate Limit** | Orders, `POST /orders` | 10 requisições a cada 10 s. Acima disso, responde `429` com `Retry-After`. |
| **Idempotência** | API, Payments e gateway | Header `Idempotency-Key` na criação do pedido (repetir a requisição devolve o mesmo pedido; mesma chave com outro conteúdo dá `422`). O Payments tem um pagamento único por pedido, e o gateway reconhece cobranças repetidas e não cobra duas vezes. |
| **Timeout** | Payments → gateway | 2 s para conectar e 3 s para ler. Uma resposta lenta não trava o serviço. |
| **Retry com backoff exponencial** | Payments → gateway | Até 3 tentativas, esperando 1 s e depois 2 s. Só tenta de novo em timeout e erros 5xx. |
| **Circuit Breaker** | Payments → gateway | Janela de 10 chamadas. Com 50% de falhas o circuito abre por 30 s e para de chamar o gateway. Depois testa 3 chamadas antes de fechar. |
| **Retry via fila + DLQ** | SQS | Mensagens que falham voltam para a fila e são reprocessadas. Depois de 10 tentativas vão para a Dead Letter Queue. |

### Gateway de pagamento fake

Ele roda dentro do Payments e tem três modos, que podem ser trocados em tempo real por `POST /fake-gateway/mode/{mode}`:

- `NORMAL`: aprova a cobrança (valores acima de 500 são recusados).
- `SLOW`: demora 5 s, mais que o timeout, para testar timeout, retry e idempotência.
- `ERROR`: responde `503`, para testar retry e circuit breaker.

## Deploy na AWS

- **ECR**: guarda as imagens Docker dos dois serviços.
- **ECS Fargate**: roda os containers sem gerenciar servidores.
- **RDS PostgreSQL**: um banco por serviço, sem acesso público.
- **SQS**: 4 filas, sendo 2 principais e 2 DLQs.
- **Application Load Balancer**: ponto único de entrada. Roteia por caminho para cada serviço através dos **Target Groups**, que fazem health check em `/actuator/health`.
- **Security Groups** em cadeia: só o meu IP acessa o ALB, só o ALB acessa os serviços e só os serviços acessam os bancos.
- **SSM Parameter Store**: guarda as senhas dos bancos criptografadas (SecureString), fora do código.
- **IAM**: cada serviço tem sua própria role, com permissão só para as filas que usa (menor privilégio).
- **CloudWatch Logs**: centraliza os logs e permite ver retries, o circuit breaker abrindo e a recuperação.

## Stack

- Java 21
- Spring Boot
- Resilience4j
- Spring Cloud AWS (SQS)
- PostgreSQL
- Docker (build multi-stage, usuário não-root)
- AWS: ECS Fargate, ECR, RDS, SQS, ALB, IAM, SSM, CloudWatch

## Endpoints

**Orders**, porta 8080:

| Método | Rota | Descrição |
|---|---|---|
| `GET` / `POST` | `/menu-items` | Lista ou cria itens do cardápio |
| `GET` / `PUT` / `DELETE` | `/menu-items/{id}` | Consulta, atualiza ou remove um item |
| `POST` | `/orders` | Cria um pedido (exige o header `Idempotency-Key`) |
| `GET` | `/orders`, `/orders/{id}` | Lista ou consulta pedidos |

**Payments**, porta 8081:

| Método | Rota | Descrição |
|---|---|---|
| `GET` | `/payments?orderId={id}` | Consulta o pagamento de um pedido |
| `GET` | `/fake-gateway/mode` | Mostra o modo atual do gateway |
| `POST` | `/fake-gateway/mode/{mode}` | Troca o modo (`NORMAL`, `SLOW` ou `ERROR`) |

## Rodando localmente

Requisitos: Docker, Java 21 e credenciais da AWS configuradas (as filas SQS são reais).

```bash
# bancos locais
cd orders && docker compose up -d
cd ../payments && docker compose up -d

# serviços
cd ../orders && ./mvnw spring-boot:run
cd ../payments && ./mvnw spring-boot:run
```

O Orders precisa das variáveis `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`.
