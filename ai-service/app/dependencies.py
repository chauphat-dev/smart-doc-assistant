from functools import lru_cache

from google import genai
from qdrant_client import QdrantClient

from app.clients.embedder import GeminiEmbedder
from app.clients.vector_store import VectorStore
from app.core.config import Settings
from app.services.ingest_service import IngestService


@lru_cache
def get_settings() -> Settings:
    return Settings()


@lru_cache
def get_vector_store() -> VectorStore:
    settings = get_settings()
    return VectorStore(
        QdrantClient(url=settings.qdrant_url), settings.qdrant_collection, settings.embedding_dimensions)


@lru_cache
def get_ingest_service() -> IngestService:
    settings = get_settings()
    embedder = GeminiEmbedder(
        genai.Client(api_key=settings.gemini_api_key.get_secret_value()),
        settings.embedding_model,
        settings.embedding_dimensions,
    )
    return IngestService(
        embedder, get_vector_store(), settings.chunk_size, settings.chunk_overlap, settings.max_chunks)
