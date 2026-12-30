# drools-sandbox

A Spring Boot sandbox for experimenting with Apache Drools rule execution and dynamically generated rules.

The application exposes REST endpoints that assign an email to a team, either from a bundled DRL file or from routing rules stored in a relational database. It currently uses an embedded H2 database by default, with PostgreSQL configuration available as a commented example.

## Current stack

- Java 25
- Spring Boot 4.2.1
- Apache Drools 10.2.0
- Spring Data JPA
- H2 in-memory database
- PostgreSQL driver (optional)
- Maven
- Lombok

The Maven build and GitHub Actions workflow use JDK 25.

## Architecture

```mermaid
flowchart LR
    Client[REST client] --> EmailAPI["EmailController<br/>POST /getAssignment"]
    Client --> RulesAPI["RoutingRulesController<br/>GET/POST /routingRules /routingRule"]

    EmailAPI --> EmailService
    RulesAPI --> Repo[JPA RoutingRule repository]

    Repo --> DB[(H2 in-memory database)]

    EmailService --> StaticDRL["Static DRL<br/>email-routing.drl"]
    EmailService --> Template["Decision-table template<br/>email-routing-template.drl"]
    Template --> Repo

    StaticDRL --> Kie["KIE container / KIE session"]
    Template --> KieHelper["Generated DRL / KIE helper"]
    Kie --> Email["Email with teamAssigned"]
    KieHelper --> Email
```

### Rule paths

There are two rule paths:

1. **Static rules** — `email-routing.drl` is loaded into a `KieContainer`. It assigns `Team_A` to emails with subject `Team A` and `Team_B` to emails with subject `Team B`.
2. **Database-backed rules** — rules stored in the `routing_rule_table` table are combined with `email-routing-template.drl` to generate a DRL at request time.

The template expects each `RoutingRule` to provide an `ifcondition` and `thencondition`. For example:

```json
{
  "ifcondition": "e : Email(subject == \"Sales\")",
  "thencondition": "e.setTeamAssigned(\"Team_Sales\")",
  "version": 1
}
```

## REST endpoints

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `POST` | `/getAssignment` | Assign a team to an `Email` by running database-backed Drools rules |
| `POST` | `/routingRule` | Add a routing rule |
| `GET` | `/routingRules` | List all routing rules |

Example assignment request:

```bash
curl -X POST http://localhost:8080/getAssignment \
  -H "Content-Type: application/json" \
  -d '{"subject":"Sales","senderEmail":"sender@example.com","mailbox":"sales"}'
```

With the example Sales rule above, the response contains `"teamAssigned":"Team_Sales"`.

## Running locally

Prerequisite: JDK 25.

```bash
sdk install java 25.0.2-ms
mvn spring-boot:run
```

The application starts on port `8080` by default. The embedded H2 database is recreated at startup and erased when the application stops.

H2 console:

- URL: `http://localhost:8080/h2-console`
- JDBC URL: `jdbc:h2:mem:testdb`
- User: `sa`
- Password: empty

To use PostgreSQL instead, uncomment and configure the PostgreSQL properties in `src/main/resources/application.properties`.

## Testing

Run the complete Maven test suite:

```bash
mvn test
```

The tests cover static subject rules, database-backed generated rules, HTTP rule management, assignment through `/getAssignment`, and H2 console availability.

## Resources

- [Apache Drools documentation](https://docs.drools.org/10.2.0.Final/drools-docs/drools/getting-started/index.html)
- [Spring Boot documentation](https://spring.io/projects/spring-boot)