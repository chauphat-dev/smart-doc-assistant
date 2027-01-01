from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

from app.dependencies import get_ingest_service
from app.main import app


@pytest.fixture
def api(service):
    app.dependency_overrides[get_ingest_service] = lambda: service
    yield TestClient(app, raise_server_exceptions=False)  # without "with", lifespan does not run
    app.dependency_overrides.clear()


def ingest(api, content=b"hello", **changes):
    form = {"documentId": str(uuid4()), "docType": "TXT", "fileName": "a.txt"} | changes
    form = {key: value for key, value in form.items() if value is not None}
    return form, api.post("/ingest", data=form, files={"file": ("key", content)})


def test_health(api):
    assert api.get("/health").json() == {"status": "ok"}


def test_ingest_returns_the_contract_fields(api):
    form, response = ingest(api)
    assert response.status_code == 200
    assert response.json() == {"documentId": form["documentId"], "chunkCount": 1}


def test_unreadable_file_returns_422_with_text_detail(api):
    _, response = ingest(api, b"%PDF- rubbish", docType="PDF")
    assert response.status_code == 422
    assert response.json() == {"detail": "The PDF is damaged or not supported"}


@pytest.mark.parametrize("changes", [{"documentId": None}, {"documentId": "abc"}, {"docType": "DOCX"}])
def test_invalid_request_returns_400(api, changes):
    _, response = ingest(api, **changes)
    assert response.status_code == 400


def test_upstream_failure_returns_500(api, embedder):
    embedder.error = RuntimeError("Gemini is down")
    _, response = ingest(api)
    assert response.status_code == 500


def test_delete_vectors_returns_204(api):
    assert api.delete(f"/documents/{uuid4()}/vectors").status_code == 204
