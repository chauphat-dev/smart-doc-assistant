class UnreadableDocumentError(Exception):
    """The file itself is the problem, so trying again will not help. The message is shown to the user."""
