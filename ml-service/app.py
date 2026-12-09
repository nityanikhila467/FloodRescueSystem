"""
Minimal Stub Python ML REST Service
Provides a mock severity prediction endpoint for integration testing.
SRS Reference: Section 3.1 (F8), Section 3.2 (ML Interface)
"""

from flask import Flask, request, jsonify

app = Flask(__name__)

SEVERITY_RANKS = {"LOW": 1, "MEDIUM": 2, "HIGH": 3, "CRITICAL": 4}

@app.route('/health', methods=['GET'])
def health():
    return jsonify({"status": "UP", "service": "ML Severity Prediction Stub"})

@app.route('/predict', methods=['POST'])
def predict():
    """
    Stub severity prediction endpoint.
    Accepts JSON features and returns a mock severity category.
    SRS Supported values: CRITICAL, HIGH, MEDIUM, LOW
    """
    data = request.get_json(silent=True) or {}
    
    # Category-aware people count: uses people_affected if present,
    # otherwise checks category-specific fields without inventing values.
    people = data.get('people_affected')
    if people is None:
        people = (data.get('critical_patients', 0) + data.get('patients', 0)
                  + data.get('people_in_immediate_danger', 0)
                  + data.get('children', 0) + data.get('elderly', 0))
        if people == 0:
            people = 1

    immediate_danger = data.get('immediate_danger', False)

    # Base severity from immediate danger and people affected
    if immediate_danger or people >= 10:
        base_severity = "CRITICAL"
    elif people >= 5:
        base_severity = "HIGH"
    elif people >= 2:
        base_severity = "MEDIUM"
    else:
        base_severity = "LOW"

    # Sustenance deprivation hours for FOOD (hours_since_last_meal) and WATER (hours_since_last_drink)
    # Rules: 48 hours or more is HIGH, 24 to 47 is MEDIUM, under 24 stays as it is now.
    # Keep people_affected and immediate_danger working as before, and keep the most severe result.
    hours = None
    req_type = data.get('request_type')
    if req_type == 'FOOD' or 'hours_since_last_meal' in data or 'hoursSinceLastMeal' in data:
        hours = data.get('hours_since_last_meal', data.get('hoursSinceLastMeal'))
    elif req_type == 'WATER' or 'hours_since_last_drink' in data or 'hoursSinceLastDrink' in data:
        hours = data.get('hours_since_last_drink', data.get('hoursSinceLastDrink'))

    if hours is None:
        if 'hours_since_last_meal' in data or 'hoursSinceLastMeal' in data:
            hours = data.get('hours_since_last_meal', data.get('hoursSinceLastMeal'))
        elif 'hours_since_last_drink' in data or 'hoursSinceLastDrink' in data:
            hours = data.get('hours_since_last_drink', data.get('hoursSinceLastDrink'))

    hour_severity = "LOW"
    if hours is not None:
        try:
            h = float(hours)
            if h >= 48:
                hour_severity = "HIGH"
            elif h >= 24:
                hour_severity = "MEDIUM"
            else:
                hour_severity = "LOW"
        except (ValueError, TypeError):
            hour_severity = "LOW"

    # Retain the most severe result
    if SEVERITY_RANKS.get(hour_severity, 1) > SEVERITY_RANKS.get(base_severity, 1):
        predicted_severity = hour_severity
    else:
        predicted_severity = base_severity

    return jsonify({
        "severity": predicted_severity,
        "confidence": 0.88,
        "status": "SUCCESS",
        "model_version": "stub-0.1.0"
    })

if __name__ == '__main__':
    # Runs on port 5001 as configured in Spring Boot application.properties
    app.run(host='0.0.0.0', port=5001, debug=False)
