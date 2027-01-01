from typing import Protocol

from google import genai
from google.genai.types import EmbedContentConfig

BATCH_SIZE = 50


class Embedder(Protocol):
    def embed_documents(self, texts: list[str], title: str) -> list[list[float]]: ...


class GeminiEmbedder:
    def __init__(self, client: genai.Client, model: str, dimensions: int):
        self._client = client
        self._model = model
        self._dimensions = dimensions

    def embed_documents(self, texts: list[str], title: str) -> list[list[float]]:
        vectors: list[list[float]] = []
        for i in range(0, len(texts), BATCH_SIZE):
            response = self._client.models.embed_content(
                model=self._model,
                contents=texts[i:i + BATCH_SIZE],
                config=EmbedContentConfig(
                    task_type="RETRIEVAL_DOCUMENT",
                    title=title,
                    output_dimensionality=self._dimensions,
                ),
            )
            vectors.extend(embedding.values for embedding in response.embeddings)
        return vectors
