# Python ML Severity Prediction Service (Stub)

This microservice provides a REST API for predicting flood emergency request severity (CRITICAL, HIGH, MEDIUM, LOW) based on request attributes.

## Setup Instructions

1. Create and activate a Python virtual environment:
   ```bash
   cd ml-service
   python3 -m venv venv
   source venv/bin/activate
   ```

2. Install dependencies:
   ```bash
   pip install -r requirements.txt
   ```

3. Run the service:
   ```bash
   python app.py
   ```
   The service will listen on `http://localhost:5001`.

## Endpoints

- `GET /health`: Health check endpoint.
- `POST /predict`: Severity prediction stub.
  - Request payload:
    ```json
    {
      "request_type": "MEDICAL",
      "people_affected": 3,
      "immediate_danger": true
    }
    ```
  - Response:
    ```json
    {
      "severity": "CRITICAL",
      "confidence": 0.88,
      "status": "SUCCESS",
      "model_version": "stub-0.1.0"
    }
    ```
