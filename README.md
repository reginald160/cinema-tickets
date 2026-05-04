# Cinema Tickets

Plain Java Maven implementation of the DWP cinema tickets kata.

## Requirements Implemented

- Constructor-based dependency injection in `TicketServiceImpl`
- Default constructor wiring:
  - `TicketPaymentServiceImpl`
  - `SeatReservationServiceImpl`
- Immutable `TicketTypeRequest`
- Purchase validation before payment or seat reservation
- Ticket price and purchase limit configuration via `application.properties`
- Unit tests using JUnit 5 and Mockito

## Business Rules

- `accountId` must not be null and must be greater than `0`
- Ticket requests must not be null or empty
- Each ticket request must not be null
- Ticket type must not be null
- Ticket quantity must be greater than `0`
- Total ticket count must not exceed the configured max limit
- Child tickets require at least one adult ticket
- Infant tickets require at least one adult ticket
- Infant count must not exceed adult count

## Pricing And Seats

Configured in:

```text
src/main/resources/application.properties
```

Current values:

```properties
ticket.purchase.max-limit=25
ticket.price.adult=25
ticket.price.child=15
ticket.price.infant=0
```

Seats are reserved for adult and child tickets only. Infants do not receive seats.

## Run Tests

From the project root:

```powershell
mvn test
```

If Maven is not on your PATH, you can use IntelliJ's bundled Maven:

```powershell
& 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.1\plugins\maven\lib\maven3\bin\mvn.cmd' test
```

## Notes

This is not a Spring Boot or API project. It does not include controllers, Swagger, or web dependencies. All behavior is verified with unit tests.
