import re
import unicodedata
from dataclasses import dataclass
from uuid import UUID, uuid5


@dataclass(frozen=True)
class Chunk:
    document_id: UUID
    page_number: int
    chunk_index: int
    text: str

    def point_id(self) -> str:
        return str(uuid5(self.document_id, str(self.chunk_index)))


def clean(text: str) -> str:
    return re.sub(r"\s+", " ", unicodedata.normalize("NFKC", text)).strip()


def chunk_pages(pages: dict[int, str], document_id: UUID, chunk_size: int, overlap: int) -> list[Chunk]:
    """chunk_index counts through the whole document, because point_id is built from it."""
    chunks: list[Chunk] = []
    for page_number, text in pages.items():
        for piece in _split(clean(text), chunk_size, overlap):
            chunks.append(Chunk(document_id, page_number, len(chunks), piece))
    return chunks


def _split(text: str, chunk_size: int, overlap: int) -> list[str]:
    if overlap >= chunk_size:
        raise ValueError("overlap must be smaller than chunk_size")
    pieces: list[str] = []
    start = 0
    while start < len(text):
        end = min(start + chunk_size, len(text))
        if end < len(text):
            last_space = text.rfind(" ", start, end)
            if last_space > start + overlap:
                end = last_space
        pieces.append(text[start:end].strip())
        if end == len(text):
            break
        start = end - overlap  # from the real end, so nothing between two chunks is skipped
    return pieces
