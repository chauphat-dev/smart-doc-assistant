from uuid import uuid4

import pytest

from app.core.errors import UnreadableDocumentError

TEXT = b"word " * 100


def test_same_document_twice_is_not_duplicated(service, client):
    document_id = uuid4()
    count = service.ingest(document_id, TEXT, "TXT", "a.txt")
    assert count > 1
    assert service.ingest(document_id, TEXT, "TXT", "a.txt") == count
    assert client.count("test").count == count


def test_same_file_name_does_not_overwrite_another_document(service, client):
    count = service.ingest(uuid4(), TEXT, "TXT", "a.txt")
    service.ingest(uuid4(), TEXT, "TXT", "a.txt")
    assert client.count("test").count == 2 * count


def test_failed_embedding_keeps_old_vectors(service, embedder, client):
    document_id = uuid4()
    count = service.ingest(document_id, TEXT, "TXT", "a.txt")
    embedder.error = RuntimeError("Gemini is down")
    with pytest.raises(RuntimeError):
        service.ingest(document_id, b"new text", "TXT", "a.txt")
    assert client.count("test").count == count


def test_too_long_document_is_rejected_before_embedding(service, embedder):
    with pytest.raises(UnreadableDocumentError, match="too long"):
        service.ingest(uuid4(), b"word " * 1000, "TXT", "a.txt")
    assert embedder.calls == 0
