# Flood Rescue & Resource Allocation System

**Course**: CS1207 Object Oriented Programming Lab  
**Group Number**: II-1  
**Team Members**:
- Sharanya Mamunuru (25CSB0A88)
- Nitya Nikhila (25CSB0A31)
- Pranavi Ivaturi (25CSB0A87)
- Kavya Sivakumar (25CSB0A92)

---

## 1. Project Technology Stack

- **Java**: 21 (LTS)
- **Framework**: Spring Boot 3.3.4
- **Build Tool**: Apache Maven
- **Database**: MySQL 8.x
- **Persistence & ORM**: Spring Data JPA & Hibernate (`spring-boot-starter-data-jpa`)
- **Frontend**: HTML5, Vanilla CSS, JavaScript (ES6+), Bootstrap 5
- **Machine Learning**: Python Flask REST Service (`/predict`)
- **API Style**: JSON REST APIs

---

## 2. Shared Project Architecture

This application uses a modular, layered structure within a single Spring Boot application:

```text
com.floodrescue
├── config/             # Spring configuration (RestTemplate, AppConfig)
├── model/              # JPA @Entity Domain models
│   ├── enums/          # RequestType, Severity, RequestStatus, AccessDifficulty
│   ├── Zone.java       # Predefined flood zone entity
│   ├── RequestEvent.java # History & audit trail entity
│   └── EmergencyRequest.java (Abstract @Entity, SINGLE_TABLE inheritance)
│       ├── MedicalRequest.java (@DiscriminatorValue("MEDICAL"))
│       ├── FoodRequest.java    (@DiscriminatorValue("FOOD"))
│       ├── WaterRequest.java   (@DiscriminatorValue("WATER"))
│       ├── RescueRequest.java  (@DiscriminatorValue("RESCUE"))
│       └── EvacuationRequest.java (@DiscriminatorValue("EVACUATION"))
├── repository/         # Spring Data JPA repositories (extends JpaRepository)
│   ├── ZoneRepository.java
│   ├── HistoryRepository.java
│   └── EmergencyRequestRepository.java
├── service/            # Business logic
└── controller/         # REST API endpoints
    └── ZoneController.java
```

---

## 3. Database Configuration

Database credentials are parameterized in `src/main/resources/application.properties` and do not use hard-coded passwords:

```properties
spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/flood_rescue_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC}
spring.datasource.username=${DB_USERNAME:root}
spring.datasource.password=${DB_PASSWORD:}
```

### To run with custom MySQL credentials:
Set the environment variables before starting the application:
```bash
export DB_USERNAME="your_mysql_username"
export DB_PASSWORD="your_mysql_password"
```

---

## 4. Running the Application

### A. Python ML Microservice (Stub)
1. Navigate to the ML directory:
   ```bash
   cd ml-service
   python3 -m venv venv
   source venv/bin/activate
   pip install -r requirements.txt
   ```
2. Start the ML service:
   ```bash
   python app.py
   ```
   *The service will start on `http://localhost:5001`.*

### B. Spring Boot Application
1. Compile and run automated unit tests:
   ```bash
   mvn clean test
   ```
2. Start the Spring Boot application:
   ```bash
   mvn spring-boot:run
   ```
3. Open your browser and navigate to:
   ```
   http://localhost:8080
   ```

---

## 5. Team Responsibilities & Module Navigation

- **Person 1 (Sharanya)**: Emergency Reporting & Intake Form, Subtype Field Validation, ML Severity Trigger.
- **Person 2 (Kavya)**: Rescue & Evacuation Operations, Priority Queue Ordering, Tie-breakers, Field Updates.
- **Person 3 (Pranavi)**: Supply & Shelter Allocation, Inventory Tracking, Quantity Distribution (Requested, Recommended, Allocated, Delivered).
- **Person 4 (Nitya)**: Dynamic Re-planning, ML Error Handling/Fallbacks, Reprioritization, and Request History Audit Trail.
