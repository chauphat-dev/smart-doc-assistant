from uuid import uuid4

import pytest

from app.processing.chunker import chunk_pages

DOC = uuid4()


def test_empty_text_has_no_chunks():
    assert chunk_pages({1: "  \n "}, DOC, 800, 150) == []


def test_short_text_is_one_chunk():
    assert [c.text for c in chunk_pages({1: "xin  chào"}, DOC, 800, 150)] == ["xin chào"]


def test_no_text_is_lost_around_a_long_word():
    markers = [f"<{i:03d}>" for i in range(180)]  # 900 characters without a space
    text = "a" * 300 + " " + "".join(markers) + " " + "tail " * 100
    chunks = chunk_pages({1: text}, DOC, 800, 150)
    assert [m for m in markers if not any(m in c.text for c in chunks)] == []


def test_index_continues_across_pages():
    chunks = chunk_pages({1: "word " * 300, 2: "", 3: "last page"}, DOC, 800, 150)
    assert [c.chunk_index for c in chunks] == list(range(len(chunks)))
    assert chunks[-1].page_number == 3
    assert len({c.point_id() for c in chunks}) == len(chunks)


def test_point_id_is_stable_and_unique_per_document():
    first, again, other = (chunk_pages({1: "same"}, d, 800, 150)[0] for d in (DOC, DOC, uuid4()))
    assert first.point_id() == again.point_id()
    assert first.point_id() != other.point_id()


def test_overlap_must_be_smaller_than_chunk_size():
    with pytest.raises(ValueError):
        chunk_pages({1: "text"}, DOC, 100, 100)
