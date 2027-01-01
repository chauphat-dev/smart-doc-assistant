from uuid import UUID

from qdrant_client import QdrantClient, models

from app.processing.chunker import Chunk

UPSERT_BATCH_SIZE = 100  # a 3072-dimension vector is about 68 KB of JSON, and Qdrant rejects bodies over 32 MB


class VectorStore:
    def __init__(self, client: QdrantClient, collection: str, dimensions: int):
        self._client = client
        self._collection = collection
        self._dimensions = dimensions

    def ensure_collection(self) -> None:
        if self._client.collection_exists(self._collection):
            return
        self._client.create_collection(
            self._collection,
            vectors_config=models.VectorParams(size=self._dimensions, distance=models.Distance.COSINE),
        )
        self._client.create_payload_index(
            self._collection, "document_id", models.PayloadSchemaType.KEYWORD)

    def replace(self, document_id: UUID, chunks: list[Chunk], vectors: list[list[float]]) -> None:
        """Deletes first: if the document now has fewer chunks, upsert alone would leave the old extra ones."""
        points = [
            models.PointStruct(
                id=chunk.point_id(),
                vector=vector,
                payload={
                    "document_id": str(chunk.document_id),
                    "page_number": chunk.page_number,
                    "chunk_index": chunk.chunk_index,
                    "text": chunk.text,
                },
            )
            for chunk, vector in zip(chunks, vectors, strict=True)
        ]
        self.delete_by_document(document_id)
        for i in range(0, len(points), UPSERT_BATCH_SIZE):
            self._client.upsert(self._collection, points[i:i + UPSERT_BATCH_SIZE], wait=True)

    def delete_by_document(self, document_id: UUID) -> None:
        condition = models.FieldCondition(key="document_id", match=models.MatchValue(value=str(document_id)))
        self._client.delete(
            self._collection,
            points_selector=models.FilterSelector(filter=models.Filter(must=[condition])),
            wait=True,
        )
