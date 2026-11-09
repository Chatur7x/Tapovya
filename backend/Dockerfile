FROM python:3.12-slim

WORKDIR /srv

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY alembic.ini .
COPY alembic/ ./alembic/
COPY app/ ./app/

# Migrations are the source of truth for schema; run them at container start.
RUN useradd -r -u 10001 tapovya && mkdir -p /data/media && chown -R tapovya:tapovya /srv /data/media
USER tapovya

CMD ["sh", "-c", "python -m alembic upgrade head && python -m uvicorn app.main:app --host 0.0.0.0 --port 8000"]
