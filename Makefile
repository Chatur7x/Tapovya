.PHONY: help backend-install backend-test backend-run backend-seed android-test android-build openapi

help:
	@echo "Tapovya developer commands"
	@echo "  backend-install  install backend deps into .venv"
	@echo "  backend-test     run backend pytest suite"
	@echo "  backend-run      run FastAPI dev server (sqlite, mock AI)"
	@echo "  backend-seed     seed demo data into the sqlite dev db"
	@echo "  android-test     run Android unit tests (needs Android SDK)"
	@echo "  android-build    assemble debug APK (needs Android SDK)"
	@echo "  openapi          regenerate docs/openapi.json from the live app"

backend-install:
	cd backend && python3 -m venv .venv && . .venv/bin/activate && pip install -r requirements.txt -r requirements-dev.txt

backend-test:
	cd backend && . .venv/bin/activate && pytest -q

backend-run:
	cd backend && . .venv/bin/activate && uvicorn app.main:app --reload --port 8000

backend-seed:
	cd backend && . .venv/bin/activate && python -m app.seed

android-test:
	cd android && ./gradlew :app:testDebugUnitTest

android-build:
	cd android && ./gradlew :app:assembleDebug

openapi:
	cd backend && . .venv/bin/activate && python -m app.gen_openapi ../docs/openapi.json
