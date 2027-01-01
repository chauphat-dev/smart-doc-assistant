from typing import Annotated, Literal
from uuid import UUID

from fastapi import APIRouter, Depends, Form, UploadFile

from app.dependencies import get_ingest_service
from app.schemas.ingest import IngestResponse
from app.services.ingest_service import IngestService

router = APIRouter()
Service = Annotated[IngestService, Depends(get_ingest_service)]


# Plain def, not async def: the work is blocking, so FastAPI must run it in a worker thread.
@router.post("/ingest")
def post_ingest(
    service: Service,
    file: UploadFile,
    document_id: Annotated[UUID, Form(alias="documentId")],
    doc_type: Annotated[Literal["PDF", "TXT"], Form(alias="docType")],
    file_name: Annotated[str, Form(alias="fileName")],
) -> IngestResponse:
    chunk_count = service.ingest(document_id, file.file.read(), doc_type, file_name)
    return IngestResponse(document_id=document_id, chunk_count=chunk_count)


@router.delete("/documents/{document_id}/vectors", status_code=204)
def delete_vectors(service: Service, document_id: UUID) -> None:
    service.delete(document_id)
