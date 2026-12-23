"""
Keyword-based rules used as fallback (or to enrich classifier output).
For each category: detection keywords, default severity, likely causes,
recommendations.
"""
from typing import List, Optional

# ---------------------------------------------------------------------------
# Keyword rules: (category, [keywords])
# Order matters — first match wins.
# ---------------------------------------------------------------------------
KEYWORD_RULES = [
    ("DATABASE", [
        "postgres", "postgresql", "jdbc", "sql", "connection refused",
        "deadlock", "transaction", "relation", "psql", "hibernate",
    ]),
    ("TIMEOUT", [
        "timed out", "timeout", "read timeout", "connection timeout",
        "gateway timeout", "504",
    ]),
    ("AUTHENTICATION", [
        "unauthorized", "forbidden", "401", "403", "invalid token",
        "token expired", "bad credentials", "access denied", "jwt",
    ]),
    ("RESOURCE", [
        "outofmemory", "out of memory", "heap", "no space", "too many open files",
        "thread pool", "cpu", "garbage collection", "oom",
    ]),
    ("DEPLOYMENT", [
        "port is already in use", "failed to start", "migration failed",
        "container exited", "exited with code", "flyway", "liquibase",
    ]),
    ("CONFIGURATION", [
        "could not resolve placeholder", "no qualifying bean",
        "invalid value for property", "failed to bind", "configuration",
    ]),
    ("RATE_LIMIT", [
        "429", "too many requests", "rate limit", "quota exceeded", "throttled",
    ]),
    ("NETWORK", [
        "unknownhost", "dns", "no route to host", "network is unreachable",
        "failed to resolve", "socket hang up", "connection reset",
    ]),
]

# Default severity per category
CATEGORY_SEVERITY = {
    "DATABASE": "HIGH",
    "NETWORK": "HIGH",
    "TIMEOUT": "HIGH",
    "AUTHENTICATION": "MEDIUM",
    "RESOURCE": "CRITICAL",
    "DEPLOYMENT": "HIGH",
    "CONFIGURATION": "MEDIUM",
    "RATE_LIMIT": "LOW",
    "UNKNOWN": "MEDIUM",
}

# Possible causes per category
CATEGORY_CAUSES = {
    "DATABASE": [
        "Database server unavailable or overloaded",
        "Incorrect database configuration (host, port, credentials)",
        "Network connectivity problem between app and database",
        "Schema mismatch or missing migration",
    ],
    "NETWORK": [
        "DNS resolution failure",
        "Firewall or security group blocking traffic",
        "Target service not listening on the expected port",
        "Transient network outage",
    ],
    "TIMEOUT": [
        "Target service responding slowly",
        "Thread pool or connection pool exhausted",
        "Network latency between services",
        "Downstream dependency under heavy load",
    ],
    "AUTHENTICATION": [
        "Invalid credentials",
        "Token expired or invalid signature",
        "Missing permissions or role",
        "Auth configuration mismatch between services",
    ],
    "RESOURCE": [
        "Memory limit reached (heap or container limit)",
        "Memory leak in application code",
        "Disk full or too many open files",
        "Thread pool saturation",
    ],
    "DEPLOYMENT": [
        "Port already bound by another process",
        "Invalid configuration for the target environment",
        "Migration failed due to schema drift",
        "Container resource limits too low",
    ],
    "CONFIGURATION": [
        "Missing required property in application.properties",
        "Typo in property name",
        "Profile not activated",
        "Environment variable missing",
    ],
    "RATE_LIMIT": [
        "Client sending too many requests",
        "Rate limit policy of upstream provider",
        "API key quota exhausted",
    ],
    "UNKNOWN": [
        "Unclassified error — inspect full logs",
        "Recent deployment or configuration change",
        "Application-specific logic",
    ],
}

# Recommendations per category
CATEGORY_RECOMMENDATIONS = {
    "DATABASE": [
        "Verify the database server is running and reachable",
        "Check credentials in configuration",
        "Validate network connectivity from application to database",
        "Inspect recent schema changes or migrations",
    ],
    "NETWORK": [
        "Verify DNS resolution of the target hostname",
        "Check firewall rules and security groups",
        "Confirm the target service is listening on the expected port",
        "Test connectivity from the application server with curl or telnet",
    ],
    "TIMEOUT": [
        "Check the target service response time",
        "Review thread pool and connection pool configuration",
        "Increase timeout if the operation is legitimately slow",
        "Add caching or async processing to reduce load",
    ],
    "AUTHENTICATION": [
        "Verify credentials and token expiration",
        "Check user permissions and role assignments",
        "Confirm JWT signing secret matches across services",
        "Review recent changes to auth configuration",
    ],
    "RESOURCE": [
        "Increase memory allocation (heap, container limits)",
        "Check for memory leaks or unbounded caches",
        "Review connection and thread pool sizing",
        "Clean up disk space if low",
    ],
    "DEPLOYMENT": [
        "Review recent deployment logs",
        "Check port availability and container health",
        "Verify configuration for the target environment",
        "Rollback if the previous version was stable",
    ],
    "CONFIGURATION": [
        "Verify all required properties are set in application.properties",
        "Check for typos in property names",
        "Ensure profiles are correctly activated",
        "Validate environment variables match expected schema",
    ],
    "RATE_LIMIT": [
        "Reduce request rate from the client",
        "Add retry with exponential backoff",
        "Request a quota increase from the provider",
        "Cache responses where possible",
    ],
    "UNKNOWN": [
        "Review the full application logs for the failing request",
        "Reproduce the issue in a controlled environment",
        "Check for recent deployments or configuration changes",
    ],
}


def detect_category(logs: str) -> Optional[str]:
    """
    Returns the first matching category from KEYWORD_RULES, or None.
    Case-insensitive matching.
    """
    lower = logs.lower()
    for category, keywords in KEYWORD_RULES:
        for kw in keywords:
            if kw in lower:
                return category
    return None


def get_severity(category: str) -> str:
    return CATEGORY_SEVERITY.get(category, "MEDIUM")


def get_causes(category: str) -> List[str]:
    return CATEGORY_CAUSES.get(category, CATEGORY_CAUSES["UNKNOWN"])


def get_recommendations(category: str) -> List[str]:
    return CATEGORY_RECOMMENDATIONS.get(category, CATEGORY_RECOMMENDATIONS["UNKNOWN"])