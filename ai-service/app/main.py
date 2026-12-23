"""
OpsLens AI — Log Analyzer service
"""
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.models.schemas import AnalyzeRequest, AnalyzeResponse
from app.services.analyzer import analyze_logs

app = FastAPI(
    title="OpsLens AI - Log Analyzer",
    description="Analyzes error logs and returns diagnosis with causes and recommendations.",
    version="0.1.0",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # internal service — restrict in production
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/health")
def health() -> dict:
    return {"status": "UP", "service": "opslens-ai"}


@app.post("/analyze", response_model=AnalyzeResponse)
def analyze(request: AnalyzeRequest) -> AnalyzeResponse:
    return analyze_logs(request.logs)