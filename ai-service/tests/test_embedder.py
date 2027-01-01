from types import SimpleNamespace

from app.clients.embedder import GeminiEmbedder


class FakeModels:
    def __init__(self):
        self.batch_sizes = []

    def embed_content(self, model, contents, config):
        self.batch_sizes.append(len(contents))
        return SimpleNamespace(embeddings=[SimpleNamespace(values=[float(text)]) for text in contents])


def test_texts_are_sent_in_batches_and_keep_their_order():
    models = FakeModels()
    embedder = GeminiEmbedder(SimpleNamespace(models=models), "model", dimensions=1)

    vectors = embedder.embed_documents([str(i) for i in range(120)], title="a.txt")

    assert models.batch_sizes == [50, 50, 20]
    assert vectors == [[float(i)] for i in range(120)]
