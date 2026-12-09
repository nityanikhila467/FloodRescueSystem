# Flood Rescue & Resource Allocation System

A web-based academic prototype for prioritizing flood emergencies, planning rescue missions and coordinating limited relief resources.

**NIT Warangal | CS1207 Object-Oriented Programming Lab | Semester 3 | Group II-1**

![Java](https://img.shields.io/badge/Java-21-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-green) ![Python](https://img.shields.io/badge/Python-Flask-blue) ![H2](https://img.shields.io/badge/Database-H2-blue) ![Docker](https://img.shields.io/badge/Docker-available-blue)

## Overview

Flood emergencies create competing demands for limited rescue teams, boats, shelter capacity and relief supplies. Our project explores how software, object-oriented design and algorithms can support coordinated decision-making under these constraints.

This is an academic simulation, not a validated emergency response platform.

## Key features

| Module | Capabilities |
| --- | --- |
| Emergency reporting | Medical, food, water, rescue and evacuation requests; input validation and status tracking |
| Severity assessment | Python REST service with rule-based severity assessment and Java-side fallback handling |
| Emergency prioritization | Priority queues, custom comparators and severity overrides |
| Rescue and evacuation | Candidate plans, constraint checks, team and boat assignment, shelter capacity, operator approval and multi-trip tracking |
| Supply logistics | Depot inventory, multi-depot sourcing, vehicle assignment, cargo suitability and multi-stop delivery planning |
| Dynamic operations | Re-planning under simulated condition changes, reprioritization and audit trails |

## Architecture

```mermaid
flowchart TD
    UI["Web interface"] --> API["Spring Boot REST controllers"]
    API --> E["Emergency reporting and priority"]
    API --> R["Rescue and evacuation"]
    API --> S["Supply logistics"]
    E --> ML["Python Flask severity API"]
    E --> DB[("H2 in-memory database")]
    S --> DB
    R --> MEM["In-memory rescue repositories"]
    R --> G["Simulated resource and shelter gateways"]
    R --> D["Dynamic re-planning"]
    D --> E
    S --> E
```

The Java backend uses controller, service, repository and domain layers, with DTOs and interfaces separating business logic from infrastructure.

## Algorithms and OOP

- Priority queues and custom comparators for emergency ordering.
- Dijkstra's shortest path algorithm over a simulated waterway graph.
- Constraint filtering and multi-factor scoring of rescue plans.
- Multi-depot sourcing and multi-stop route optimization.
- Abstract emergency request classes, subtype inheritance, encapsulation, polymorphism and interface-based design.

## Technology stack

| Layer | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 3.3.4, REST APIs |
| Frontend | HTML5, CSS, JavaScript, Bootstrap 5 |
| Database | H2 (in-memory) |
| Persistence & ORM | Spring Data JPA, Hibernate |
| Severity service | Python, Flask |
| Build and testing | Maven, JUnit, Mockito, Spring Boot Test |
| Packaging | Docker |

## Getting started

### Prerequisites

JDK 21 and Maven are required. H2 is embedded, so no separate database installation is needed for the project preview. Python 3 is needed to run the separate severity service.

```bash
git clone https://github.com/nityanikhila467/FloodRescueSystem.git
cd FloodRescueSystem
```

### Run locally with H2 (recommended)

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=preview
```

Open http://localhost:8080. The H2 preview database uses demonstration data and resets on restart. The Java backend includes fallback handling if the external severity service is unavailable.

### Optional Python severity service

In a separate terminal:

```bash
cd ml-service
python3 -m venv venv
source venv/bin/activate
pip install -r requirements.txt
python app.py
```

On Windows PowerShell, activate using `venv\Scripts\Activate.ps1`. The service runs on port 5001. See [service documentation](ml-service/README.md).

### Optional alternative database configuration (MySQL)

The repository also contains a MySQL configuration as an alternative to H2; it is not the database used for the project preview. To use this optional profile, start MySQL, configure the DB_URL, DB_USERNAME and DB_PASSWORD environment variables for your local database, and run:

```bash
mvn spring-boot:run
```

See [application configuration](src/main/resources/application.properties). Do not commit local credentials.

### Docker preview

```bash
docker build -t flood-rescue-system .
docker run --rm -p 127.0.0.1:8080:8080 flood-rescue-system
```

The image uses the H2 preview profile by default and does not include the Python service. Use it for local demonstrations, not public deployment.

## Repository structure

```text
FloodRescueSystem/
├── docs/                 # Design and integration documentation
├── ml-service/           # Python severity service
├── src/
│   ├── main/
│   │   ├── java/com/floodrescue/
│   │   │   ├── controller/
│   │   │   ├── model/
│   │   │   ├── service/
│   │   │   ├── repository/
│   │   │   ├── priority/
│   │   │   ├── ml/
│   │   │   ├── rescue/
│   │   │   └── supply/
│   │   └── resources/    # Web interface, configuration and seed data
│   └── test/             # Unit and integration tests
├── Dockerfile
└── pom.xml
```

## Testing

```bash
mvn clean test
```

The [test suite](src/test/java/com/floodrescue/) includes controller, priority queue, rescue planning, routing, supply logistics and persistence tests. Run the tests locally to verify your checkout.

## Documentation

- [Rescue module overview](docs/rescue/README.md)
- [Rescue architecture](docs/rescue/architecture.md)
- [Optimization logic](docs/rescue/optimizer.md)
- [Integration contracts](docs/rescue/integration.md)
- [Mission status transitions](docs/rescue/status.md)
- [Known limitations](docs/rescue/limitations.md)
- [Dynamic operations design notes](docs/PERSON_4_DYNAMIC_OPERATIONS.md) — specification, not a guarantee that all proposed functionality is implemented.

## Limitations and future scope

- The Python severity endpoint currently uses rules, not a trained machine learning model. Its confidence value is a demonstration placeholder.
- Flood conditions, routes and some resource/shelter gateways use simulated data.
- Rescue mission repositories use in-memory storage; records reset when the application restarts.
- Live GIS, persistent rescue storage, authentication, authorization and real-world validation are future work.

## Team

| Member | Module |
| --- | --- |
| Sharanya Mamunuru | Emergency reporting and intake |
| Kavya Sivakumar | Rescue and evacuation |
| Pranavi Ivaturi | Supply and shelter allocation |
| Nitya Nikhila | Dynamic re-planning, severity fallbacks, reprioritization and request history |

Developed collaboratively as part of the Object-Oriented Programming Laboratory at NIT Warangal.
