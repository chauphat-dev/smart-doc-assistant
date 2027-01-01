from uuid import uuid4

from app.processing.chunker import Chunk


def save(store, document_id, count):
    chunks = [Chunk(document_id, 1, i, f"text {i}") for i in range(count)]
    store.replace(document_id, chunks, [[1.0, 0.0, 0.0]] * count)


def test_replace_removes_chunks_that_no_longer_exist(store, client):
    document_id = uuid4()
    save(store, document_id, 5)
    save(store, document_id, 3)
    assert client.count("test").count == 3


def test_replace_writes_every_batch(store, client):
    save(store, uuid4(), 250)
    assert client.count("test").count == 250


def test_delete_keeps_other_documents(store, client):
    first, second = uuid4(), uuid4()
    save(store, first, 2)
    save(store, second, 3)
    store.delete_by_document(first)
    points, _ = client.scroll("test")
    assert {p.payload["document_id"] for p in points} == {str(second)}


def test_delete_unknown_document_does_nothing(store):
    store.delete_by_document(uuid4())


def test_ensure_collection_can_run_twice(store):
    store.ensure_collection()
