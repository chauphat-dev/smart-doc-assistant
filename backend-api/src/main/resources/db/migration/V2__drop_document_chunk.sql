-- Chunk nằm ở Qdrant, Java không giữ bản sao. Index và FK của bảng bị xóa theo bảng.
DROP TABLE document_chunk;

-- Cột giữ key do storage sinh ra, không phải đường dẫn trên disk.
ALTER TABLE document RENAME COLUMN file_path TO storage_key;
