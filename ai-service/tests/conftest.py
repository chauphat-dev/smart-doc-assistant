import pytest
from qdrant_client import QdrantClient

from app.clients.vector_store import VectorStore
from app.services.ingest_service import IngestService


class FakeEmbedder:
    def __init__(self):
        self.calls = 0
        self.error: Exception | None = None

    def embed_documents(self, texts, title):
        self.calls += 1
        if self.error:
            raise self.error
        return [[1.0, 0.0, 0.0] for _ in texts]


@pytest.fixture
def client():
    return QdrantClient(":memory:")


@pytest.fixture
def store(client):
    store = VectorStore(client, "test", dimensions=3)
    store.ensure_collection()
    return store


@pytest.fixture
def embedder():
    return FakeEmbedder()


@pytest.fixture
def service(embedder, store):
    return IngestService(embedder, store, chunk_size=100, overlap=10, max_chunks=20)
