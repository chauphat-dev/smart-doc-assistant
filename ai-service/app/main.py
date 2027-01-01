from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.encoders import jsonable_encoder
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from app.core.errors import UnreadableDocumentError
from app.dependencies import get_ingest_service, get_vector_store
from app.routers import health, ingest


@asynccontextmanager
async def lifespan(_: FastAPI) -> AsyncIterator[None]:
    get_vector_store().ensure_collection()
    get_ingest_service()  # a missing API key stops the app here, not at the first upload
    yield


app = FastAPI(title="Smart Doc AI Service", lifespan=lifespan)
app.include_router(health.router)
app.include_router(ingest.router)


@app.exception_handler(UnreadableDocumentError)
def handle_unreadable_document(_: Request, error: UnreadableDocumentError) -> JSONResponse:
    return JSONResponse(status_code=422, content={"detail": str(error)})


# FastAPI would answer 422, which in our contract only means "this file cannot be read".
@app.exception_handler(RequestValidationError)
def handle_invalid_request(_: Request, error: RequestValidationError) -> JSONResponse:
    return JSONResponse(status_code=400, content={"detail": jsonable_encoder(error.errors())})
