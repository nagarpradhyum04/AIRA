$ErrorActionPreference = "Stop"
Set-Location "$PSScriptRoot"
alembic upgrade head
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
