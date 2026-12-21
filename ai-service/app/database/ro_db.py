from datetime import date, datetime
from decimal import Decimal
import re
import ssl
from typing import Any
import pymysql
from pymysql.cursors import DictCursor

from app.core.config import get_settings

ALLOWED_VIEW_PATTERN = re.compile(r"\bv_ai_[a-z_]+\b", re.IGNORECASE)
FORBIDDEN_SQL_PATTERN = re.compile(
    r"\b(INSERT|UPDATE|DELETE|DROP|ALTER|CREATE|TRUNCATE|REPLACE|GRANT|REVOKE|CALL|EXEC|INTO\s+OUTFILE)\b",
    re.IGNORECASE,
)


def _normalize_value(val: Any) -> Any:
    if isinstance(val, Decimal):
        return float(val)
    if isinstance(val, (datetime, date)):
        return val.isoformat()
    return val


def normalize_rows(rows: list[dict[str, Any]]) -> list[dict[str, Any]]:
    return [{k: _normalize_value(v) for k, v in row.items()} for row in rows]


def get_ro_connection():
    settings = get_settings()
    ssl_arg = None
    if settings.db_ssl:
        ctx = ssl.create_default_context()
        ctx.check_hostname = False
        ctx.verify_mode = ssl.CERT_NONE
        ssl_arg = ctx
    return pymysql.connect(
        host=settings.db_host,
        port=settings.db_port,
        user=settings.db_ro_user,
        password=settings.db_ro_password,
        database=settings.db_name,
        ssl=ssl_arg,
        cursorclass=DictCursor,
        connect_timeout=5,
        read_timeout=10,
        autocommit=True,
    )


def execute_ro_query(sql: str, params: tuple[Any, ...] | list[Any] | None = None) -> list[dict[str, Any]]:
    """Execute a strict read-only parameterized query against v_ai_* views only."""
    cleaned = sql.strip()
    if not cleaned.upper().startswith("SELECT"):
        raise ValueError("Only SELECT queries are permitted in AI read-only layer.")
    if FORBIDDEN_SQL_PATTERN.search(cleaned):
        raise ValueError("Forbidden SQL keyword detected.")
    if not ALLOWED_VIEW_PATTERN.search(cleaned):
        raise ValueError("Queries must reference approved v_ai_* views only.")

    conn = get_ro_connection()
    try:
        with conn.cursor() as cursor:
            if params:
                cursor.execute(cleaned, params)
            else:
                cursor.execute(cleaned)
            rows = cursor.fetchall()
            return normalize_rows(list(rows))
    finally:
        conn.close()
