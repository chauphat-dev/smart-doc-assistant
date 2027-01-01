import io
import logging

from pypdf import PdfReader
from pypdf.errors import FileNotDecryptedError

from app.core.errors import UnreadableDocumentError

logger = logging.getLogger(__name__)


def parse(content: bytes, doc_type: str) -> dict[int, str]:
    """Returns the text of each page, numbered from 1."""
    pages = _parse_pdf(content) if doc_type == "PDF" else _parse_txt(content)
    if not any(text.strip() for text in pages.values()):
        raise UnreadableDocumentError("The document contains no readable text")
    return pages


def _parse_pdf(content: bytes) -> dict[int, str]:
    try:
        reader = PdfReader(io.BytesIO(content))
        return {number: page.extract_text() or "" for number, page in enumerate(reader.pages, start=1)}
    except FileNotDecryptedError as e:
        raise UnreadableDocumentError("The PDF is password protected") from e
    except Exception as e:  # pypdf raises many unrelated types on damaged files
        logger.warning("Cannot parse PDF", exc_info=True)
        raise UnreadableDocumentError("The PDF is damaged or not supported") from e


def _parse_txt(content: bytes) -> dict[int, str]:
    try:
        return {1: content.decode("utf-8-sig")}  # -sig drops the BOM that Windows editors add
    except UnicodeDecodeError as e:
        raise UnreadableDocumentError("The text file is not UTF-8 encoded") from e
