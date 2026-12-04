# Payment Gateway API

A Spring Boot REST API that enables merchants to process card payments through an acquiring bank simulator and retrieve payment details.

---

## Prerequisites & Running the Application

* **Java 17+**
* **Docker & Docker Compose** (for the acquiring bank simulator)

### 1. Start the Acquiring Bank Simulator
```bash
docker-compose up -d
```
The bank simulator runs on `http://localhost:8080`.

### 2. Run the Payment Gateway
```bash
./gradlew bootRun
```
The gateway starts on `http://localhost:8090`. Interactive Swagger/OpenAPI documentation is available at:
`http://localhost:8090/swagger-ui/index.html`


---

## API Usage & Examples

### 1. Process a Payment
`POST /payment`

#### Request
```bash
curl -X POST http://localhost:8090/payment \
  -H "Content-Type: application/json" \
  -d '{
    "card_number": "2222405343248877",
    "expiry_month": 12,
    "expiry_year": 2028,
    "currency": "GBP",
    "amount": 1050,
    "cvv": "123"
  }'
```

#### Response (`200 OK` — Authorized or Declined)
* Card numbers ending in an **odd** digit return `"Authorized"`.
* Card numbers ending in an **even** digit (except `0`) return `"Declined"`.

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "status": "Authorized",
  "last_four_card_digits": "8877",
  "expiry_month": 12,
  "expiry_year": 2028,
  "currency": "GBP",
  "amount": 1050
}
```

#### Response (`400 Bad Request` — Rejected)
Returned when input validation fails before calling the acquiring bank:
```json
{
  "status": "Rejected",
  "message": "Payment validation failed",
  "errors": [
    {
      "field": "currency",
      "message": "Currency must be one of: USD, GBP, EUR"
    }
  ]
}
```

---

### 2. Retrieve Payment Details
`GET /payment/{id}`

#### Request
```bash
curl -X GET http://localhost:8090/payment/3fa85f64-5717-4562-b3fc-2c963f66afa6
```

#### Response (`200 OK`)
```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "status": "Authorized",
  "last_four_card_digits": "8877",
  "expiry_month": 12,
  "expiry_year": 2028,
  "currency": "GBP",
  "amount": 1050
}
```
Returns `404 Not Found` if no payment exists for the given UUID.

---

## Design Notes & Assumptions

* **Card Expiry Semantics:** Cards are treated as valid through the end of their expiration month.
* **Currencies & Amounts:** Only `USD`, `GBP`, and `EUR` are accepted. Amounts are positive integers (`>= 1`) in minor currency units (e.g., `1050` = `£10.50`); zero-value authorizations are rejected.
* **Persistence & Status Mapping:**
  * `Authorized` and `Declined` payments are saved in memory and returned with `200 OK`.
  * `Rejected` requests fail validation upfront, return `400 Bad Request`, and are never persisted.
  * Bank `5xx` responses (such as `503` on cards ending in `0`) and network timeouts return `502 Bad Gateway` without saving a payment, avoiding false `Declined` states.

###  Production Considerations 
* **Distributed Transactions & Reconciliation:** to prevent unrecorded charges and state mismatches between the gateway and acquiring bank when timeouts or crashes occur.
* **Idempotency:** to prevent duplicate charges during network retries.
* **Authentication & Authorization:** Securing endpoints with merchant API keys or OAuth2 tokens.
* **Resilience & Observability:** Configuring explicit HTTP client timeouts, circuit breakers, and structured metrics/tracing around bank latency and authorization rates.