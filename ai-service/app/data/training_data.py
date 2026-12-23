"""
Labeled samples used to train the TF-IDF + LogisticRegression classifier.
Small dataset (~50 samples) — sufficient for a demo classifier.
"""

TRAINING_DATA = [
    # DATABASE
    ("Connection refused: cannot connect to PostgreSQL on port 5432", "DATABASE"),
    ("FATAL: password authentication failed for user 'opslens'", "DATABASE"),
    ("PSQLException: relation 'users' does not exist", "DATABASE"),
    ("Timeout while acquiring JDBC connection from pool", "DATABASE"),
    ("Deadlock detected in transaction", "DATABASE"),
    ("SQL Error: 23505 unique constraint violation", "DATABASE"),
    ("could not extract ResultSet", "DATABASE"),

    # NETWORK
    ("UnknownHostException: api.shop.com", "NETWORK"),
    ("No route to host", "NETWORK"),
    ("Network is unreachable", "NETWORK"),
    ("Failed to resolve hostname auth.company.com", "NETWORK"),
    ("Socket hang up", "NETWORK"),
    ("Connection reset by peer", "NETWORK"),

    # TIMEOUT
    ("Read timed out after 5000ms", "TIMEOUT"),
    ("Request timeout exceeded", "TIMEOUT"),
    ("Connection timeout after 30 seconds", "TIMEOUT"),
    ("Gateway timeout 504", "TIMEOUT"),
    ("I/O error on GET request: Read timed out", "TIMEOUT"),

    # AUTHENTICATION
    ("401 Unauthorized: invalid token", "AUTHENTICATION"),
    ("403 Forbidden: insufficient permissions", "AUTHENTICATION"),
    ("JWT signature does not match", "AUTHENTICATION"),
    ("Token has expired", "AUTHENTICATION"),
    ("Bad credentials", "AUTHENTICATION"),
    ("Access denied for user", "AUTHENTICATION"),

    # RESOURCE
    ("java.lang.OutOfMemoryError: Java heap space", "RESOURCE"),
    ("No space left on device", "RESOURCE"),
    ("Too many open files", "RESOURCE"),
    ("Thread pool exhausted, rejecting task", "RESOURCE"),
    ("CPU usage at 100%", "RESOURCE"),
    ("Garbage collection overhead exceeded", "RESOURCE"),

    # DEPLOYMENT
    ("Port 8080 is already in use", "DEPLOYMENT"),
    ("Application failed to start", "DEPLOYMENT"),
    ("Flyway migration failed at version 3", "DEPLOYMENT"),
    ("Container exited with code 137", "DEPLOYMENT"),
    ("Failed to start bean 'webServerStartStop'", "DEPLOYMENT"),

    # CONFIGURATION
    ("Could not resolve placeholder 'app.jwt.secret'", "CONFIGURATION"),
    ("No qualifying bean of type 'RestClient$Builder'", "CONFIGURATION"),
    ("Invalid value for property 'server.port'", "CONFIGURATION"),
    ("Unknown property in application.yml", "CONFIGURATION"),
    ("Failed to bind configuration properties", "CONFIGURATION"),

    # RATE_LIMIT
    ("429 Too Many Requests", "RATE_LIMIT"),
    ("Rate limit exceeded: 100 req/min", "RATE_LIMIT"),
    ("Quota exceeded for API key", "RATE_LIMIT"),
    ("Request throttled by upstream", "RATE_LIMIT"),
]