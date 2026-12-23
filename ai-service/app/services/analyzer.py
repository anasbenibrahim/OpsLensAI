"""
Combines TF-IDF classifier and rules-based fallback:
- Classifier's category is used if confidence >= 0.4
- Otherwise rules engine is used (if it detects a category)
- Causes and recommendations are always enriched with rules output
- Severity is derived from category defaults
"""
from app.models.schemas import AnalyzeResponse
from app.services.classifier import classify
from app.services.rules import (
    detect_category,
    get_causes,
    get_recommendations,
    get_severity,
)

CONFIDENCE_THRESHOLD = 0.4


def analyze_logs(logs: str) -> AnalyzeResponse:
    # 1. Classifier
    clf_category, confidence = classify(logs)

    # 2. Rules fallback
    rules_category = detect_category(logs)

    # 3. Decide final category
    if confidence >= CONFIDENCE_THRESHOLD:
        category = clf_category
        source = "TFIDF"
    elif rules_category is not None:
        category = rules_category
        source = "RULES"
        confidence = 0.0
    else:
        category = clf_category or "UNKNOWN"
        source = "TFIDF_FALLBACK"

    # 4. Severity + causes + recommendations
    severity = get_severity(category)
    causes = get_causes(category)
    recommendations = get_recommendations(category)

    return AnalyzeResponse(
        category=category,
        severity=severity,
        possibleCauses=causes,
        recommendations=recommendations,
        source=source,
        confidence=round(confidence, 3),
    )