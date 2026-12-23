"""
TF-IDF + Logistic Regression classifier over labeled log samples.
Model is trained once and cached on disk (app/model.pkl).
"""
import os
import pickle
from typing import Tuple

from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.pipeline import Pipeline

from app.data.training_data import TRAINING_DATA

MODEL_PATH = os.path.join(os.path.dirname(__file__), "..", "model.pkl")

_model: Pipeline | None = None


def _train() -> Pipeline:
    texts = [t for t, _ in TRAINING_DATA]
    labels = [l for _, l in TRAINING_DATA]

    pipeline = Pipeline([
        ("tfidf", TfidfVectorizer(ngram_range=(1, 2), lowercase=True)),
        ("clf", LogisticRegression(max_iter=1000, random_state=42)),
    ])
    pipeline.fit(texts, labels)

    with open(MODEL_PATH, "wb") as f:
        pickle.dump(pipeline, f)
    return pipeline


def _load_or_train() -> Pipeline:
    global _model
    if _model is not None:
        return _model
    if os.path.exists(MODEL_PATH):
        with open(MODEL_PATH, "rb") as f:
            _model = pickle.load(f)
    else:
        _model = _train()
    return _model


def classify(text: str) -> Tuple[str, float]:
    """
    Returns (predicted_category, confidence 0.0–1.0).
    """
    pipeline = _load_or_train()
    proba = pipeline.predict_proba([text])[0]
    idx = proba.argmax()
    return pipeline.classes_[idx], float(proba[idx])


def reset_model() -> None:
    """Used by tests to force re-training."""
    global _model
    _model = None
    if os.path.exists(MODEL_PATH):
        os.remove(MODEL_PATH)