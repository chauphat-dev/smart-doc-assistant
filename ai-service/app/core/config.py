from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    gemini_api_key: SecretStr
    embedding_model: str = "gemini-embedding-001"
    embedding_dimensions: int = 3072

    qdrant_url: str = "http://localhost:6333"
    qdrant_collection: str = "document_chunks"

    chunk_size: int = 800
    chunk_overlap: int = 150
    max_chunks: int = 2000
