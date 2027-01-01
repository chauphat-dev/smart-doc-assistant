import io

import pytest
from pypdf import PdfWriter

from app.core.errors import UnreadableDocumentError
from app.processing.parser import parse


def blank_pdf(password: str | None = None) -> bytes:
    writer = PdfWriter()
    writer.add_blank_page(width=200, height=200)
    if password:
        writer.encrypt(password, algorithm="AES-256")
    buffer = io.BytesIO()
    writer.write(buffer)
    return buffer.getvalue()


def test_txt_is_one_page():
    assert parse("Xin chào".encode(), "TXT") == {1: "Xin chào"}


def test_txt_bom_is_removed():
    assert parse(b"\xef\xbb\xbfhello", "TXT") == {1: "hello"}


@pytest.mark.parametrize(("content", "doc_type", "message"), [
    (b"%PDF-1.7 rubbish", "PDF", "The PDF is damaged or not supported"),
    (blank_pdf("secret"), "PDF", "The PDF is password protected"),
    (blank_pdf(), "PDF", "The document contains no readable text"),
    (b"  \n", "TXT", "The document contains no readable text"),
    (b"\xff\xfe", "TXT", "The text file is not UTF-8 encoded"),
])
def test_unreadable_file_says_why(content, doc_type, message):
    with pytest.raises(UnreadableDocumentError, match=message):
        parse(content, doc_type)
