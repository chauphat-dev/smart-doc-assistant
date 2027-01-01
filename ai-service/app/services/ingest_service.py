from uuid import UUID

from app.clients.embedder import Embedder
from app.clients.vector_store import VectorStore
from app.core.errors import UnreadableDocumentError
from app.processing.chunker import chunk_pages
from app.processing.parser import parse


class IngestService:
    def __init__(self, embedder: Embedder, store: VectorStore, chunk_size: int, overlap: int, max_chunks: int):
        self._embedder = embedder
        self._store = store
        self._chunk_size = chunk_size
        self._overlap = overlap
        self._max_chunks = max_chunks

    def ingest(self, document_id: UUID, content: bytes, doc_type: str, file_name: str) -> int:
        chunks = chunk_pages(parse(content, doc_type), document_id, self._chunk_size, self._overlap)
        if len(chunks) > self._max_chunks:
            raise UnreadableDocumentError("The document is too long")

        # Embed everything before touching the store: if this fails, the old vectors are still complete.
        vectors = self._embedder.embed_documents([chunk.text for chunk in chunks], title=file_name)
        self._store.replace(document_id, chunks, vectors)
        return len(chunks)

    def delete(self, document_id: UUID) -> None:
        self._store.delete_by_document(document_id)
