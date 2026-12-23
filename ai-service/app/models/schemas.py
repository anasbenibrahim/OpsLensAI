from typing import List
from pydantic import BaseModel, Field


class AnalyzeRequest(BaseModel):
    logs: str = Field(..., min_length=1, max_length=50_000)


class AnalyzeResponse(BaseModel):
    category: str
    severity: str
    possibleCauses: List[str]
    recommendations: List[str]
    source: str
    confidence: float