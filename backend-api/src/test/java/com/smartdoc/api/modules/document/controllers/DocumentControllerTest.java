package com.smartdoc.api.modules.document.controllers;

import com.smartdoc.api.common.exceptions.BadRequestException;
import com.smartdoc.api.common.exceptions.ConflictException;
import com.smartdoc.api.common.exceptions.NotFoundException;
import com.smartdoc.api.common.web.GlobalExceptionHandler;
import com.smartdoc.api.modules.document.enums.DocumentStatus;
import com.smartdoc.api.modules.document.enums.DocumentType;
import com.smartdoc.api.modules.document.records.DocumentResponse;
import com.smartdoc.api.modules.document.records.DocumentSummary;
import com.smartdoc.api.modules.document.services.DocumentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@WebMvcTest(DocumentController.class)
@Import(GlobalExceptionHandler.class)
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    private static final String BASE_URL = "/api/v1/documents/{id}";

    @Test
    @DisplayName("GET /api/v1/documents/{id} - 200 OK khi ID hợp lệ và tồn tại")
    void getDocumentById_WhenValidId_ShouldReturn200AndDocument() throws Exception {
        // 1. Arrange - Khởi tạo đúng 10 trường của DocumentResponse record
        UUID validId = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();

        DocumentResponse mockResponse = new DocumentResponse(
                validId,
                "Báo cáo tài chính Q3",
                "financial_report_q3.pdf",
                DocumentType.PDF, // hoặc giá trị enum DocumentType tương ứng
                1048576L,
                DocumentStatus.READY, // hoặc giá trị enum DocumentStatus tương ứng
                12,
                null,
                now,
                now
        );

        when(documentService.findById(validId)).thenReturn(mockResponse);

        // 2. Act & 3. Assert - Chỉ assert các trường thực tế có trong DocumentResponse
        mockMvc.perform(get(BASE_URL, validId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(validId.toString()))
                .andExpect(jsonPath("$.title").value("Báo cáo tài chính Q3"))
                .andExpect(jsonPath("$.fileName").value("financial_report_q3.pdf"))
                .andExpect(jsonPath("$.fileSize").value(1048576))
                .andExpect(jsonPath("$.chunkCount").value(12));

        verify(documentService).findById(validId);
    }

    @Test
    @DisplayName("GET /api/v1/documents/{id} - 404 Not Found khi tài liệu không tồn tại")
    void getDocumentById_WhenNotFound_ShouldReturn404ProblemDetail() throws Exception {
        // 1. Arrange - Dùng đúng constructor 1 tham số String của NotFoundException
        UUID nonExistentId = UUID.randomUUID();
        String expectedMessage = "Document not found with id: " + nonExistentId;

        when(documentService.findById(nonExistentId))
                .thenThrow(new NotFoundException(expectedMessage));

        // 2. Act & 3. Assert - Khớp đúng title và detail từ GlobalExceptionHandler
        mockMvc.perform(get(BASE_URL, nonExistentId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.detail").value(expectedMessage));

        verify(documentService).findById(nonExistentId);
    }

    @Test
    @DisplayName("GET /api/v1/documents/{id} - 400 Bad Request khi UUID sai định dạng")
    void getDocumentById_WhenInvalidUUIDFormat_ShouldReturn400ProblemDetail() throws Exception {
        // 1. Arrange
        String invalidId = "not-a-valid-uuid";

        // 2. Act & 3. Assert - Khớp title với MethodArgumentTypeMismatch trong GlobalExceptionHandler
        mockMvc.perform(get(BASE_URL, invalidId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Method Argument Type Mismatch"));

        verifyNoInteractions(documentService);
    }


    @Test
    @DisplayName("GET /api/v1/documents - 200 OK và trả về danh sách phân trang thành công")
    void getDocuments_ShouldReturnDocumentPage() throws Exception {
        // 1. Arrange
        UUID docId = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();

        // Giả lập 1 bản ghi DocumentSummary (điều chỉnh các trường theo đúng record của dự án bạn)
        DocumentSummary summary = new DocumentSummary(
                docId,
                "Báo cáo tài chính Q3",
                "financial_report_q3.pdf",
                DocumentType.PDF,
                1048576L,
                DocumentStatus.READY,
                12,
                now,
                now
        );

        // Tạo đối tượng Page giả lập trả về từ Service
        Page<DocumentSummary> mockPage = new PageImpl<>(
                List.of(summary),
                PageRequest.of(0, 10),
                1L
        );

        // Mock Service: chấp nhận mọi tham số lọc và phân trang truyền vào
        when(documentService.findAllByStatusAndType(any(), any(), any(Pageable.class)))
                .thenReturn(mockPage);

        // 2. Act & 3. Assert
        mockMvc.perform(get("/api/v1/documents")
                        .param("docType", "PDF")
                        .param("status", "READY")
                        .param("page", "0")
                        .param("size", "10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                // Kiểm tra mảng nội dung bên trong Page (mặc định Spring Data trả về trường "content")
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(docId.toString()))
                .andExpect(jsonPath("$.content[0].title").value("Báo cáo tài chính Q3"))
                .andExpect(jsonPath("$.content[0].fileName").value("financial_report_q3.pdf"))
                // Kiểm tra metadata phân trang
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.number").value(0));

        // Xác minh service được gọi đúng 1 lần
        verify(documentService).findAllByStatusAndType(any(), any(), any(Pageable.class));
    }

    @Test
    @DisplayName("DELETE /api/v1/documents/{id} - 204 No Content when success")
    void deleteDocumentById_WhenValidId_ShouldReturn204NoContent() throws Exception {
        // 1. Arrange
        UUID validId = UUID.randomUUID();

        // 2. Act & 3. Assert
        mockMvc.perform(delete(BASE_URL, validId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(documentService).deleteById(validId);
    }

    @Test
    @DisplayName("DELETE /api/v1/documents/{id} - 404 Not Found if document is not found")
    void deleteDocumentById_WhenNotFound_ShouldReturn404ProblemDetail() throws Exception {
        // 1. Arrange
        UUID nonExistentId = UUID.randomUUID();
        String expectedMessage = "Document not found with id: " + nonExistentId;

        doThrow(new NotFoundException(expectedMessage))
                .when(documentService).deleteById(nonExistentId);

        // 2. Act & 3. Assert
        mockMvc.perform(delete(BASE_URL, nonExistentId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.detail").value(expectedMessage));

        verify(documentService).deleteById(nonExistentId);
    }

    @Test
    @DisplayName("DELETE /api/v1/documents/{id} - 409 Conflict when document is PROCESSING")
    void deleteDocumentById_WhenConflict_ShouldReturn409ProblemDetail() throws Exception {
        // 1. Arrange
        UUID processingId = UUID.randomUUID();
        String expectedMessage = "Document is currently processing and cannot be deleted";

        doThrow(new ConflictException(expectedMessage))
                .when(documentService).deleteById(processingId);

        // 2. Act & 3. Assert
        mockMvc.perform(delete(BASE_URL, processingId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Resource Conflict"))
                .andExpect(jsonPath("$.detail").value(expectedMessage));

        verify(documentService).deleteById(processingId);
    }

    @Test
    @DisplayName("DELETE /api/v1/documents/{id} - 400 Bad Request when UUID is in wrong format")
    void deleteDocumentById_WhenInvalidUUIDFormat_ShouldReturn400ProblemDetail() throws Exception {
        // 1. Arrange
        String invalidId = "not-a-valid-uuid";

        // 2. Act & 3. Assert
        mockMvc.perform(delete(BASE_URL, invalidId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Method Argument Type Mismatch"));

        verifyNoInteractions(documentService);
    }

    @Test
    @DisplayName("GET /api/v1/documents?sort=hacker - 400 Bad Request as ProblemDetail")
    void getDocuments_WhenSortIsNotAllowed_ShouldReturn400ProblemDetail() throws Exception {
        when(documentService.findAllByStatusAndType(any(), any(), any(Pageable.class)))
                .thenThrow(new BadRequestException("Cannot sort by 'hacker'"));

        mockMvc.perform(get("/api/v1/documents").param("sort", "hacker"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value("Cannot sort by 'hacker'"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("PATCH /api/v1/documents - 405 raised by the framework is also a ProblemDetail")
    void patchDocuments_WhenMethodIsNotSupported_ShouldReturn405ProblemDetail() throws Exception {
        mockMvc.perform(patch("/api/v1/documents"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.title").value("Method Not Allowed"))
                .andExpect(jsonPath("$.instance").value("/api/v1/documents"))
                .andExpect(jsonPath("$.timestamp").exists());

        verifyNoInteractions(documentService);
    }

    @Test
    @DisplayName("POST /api/v1/documents - 202 Accepted with Location when the upload is valid")
    void upload_WhenFileIsValid_ShouldReturn202WithLocation() throws Exception {
        UUID id = UUID.randomUUID();
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF-1.7".getBytes());
        when(documentService.upload(file, "Báo cáo")).thenReturn(new DocumentResponse(
                id, "Báo cáo", "a.pdf", DocumentType.PDF, 8L, DocumentStatus.PROCESSING, 0, null,
                LocalDateTime.now(), null));

        mockMvc.perform(multipart("/api/v1/documents").file(file).param("title", "Báo cáo"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", endsWith("/api/v1/documents/" + id)))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(jsonPath("$.storageKey").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/v1/documents - 400 ProblemDetail when the file part is missing")
    void upload_WhenFilePartIsMissing_ShouldReturn400ProblemDetail() throws Exception {
        mockMvc.perform(multipart("/api/v1/documents").param("title", "Báo cáo"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.timestamp").exists());

        verifyNoInteractions(documentService);
    }

    @Test
    @DisplayName("POST /api/v1/documents/{id}/retry - 202 Accepted with the Location of the document")
    void retryDocument_WhenInError_ShouldReturn202WithLocation() throws Exception {
        UUID id = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        when(documentService.retry(id)).thenReturn(new DocumentResponse(
                id, "Report", "report.pdf", DocumentType.PDF, 8L, DocumentStatus.PROCESSING, 0, null, now, now));

        mockMvc.perform(post(BASE_URL + "/retry", id))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "http://localhost/api/v1/documents/" + id))
                .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    @DisplayName("POST /api/v1/documents/{id}/retry - 404 Not Found if document is not found")
    void retryDocument_WhenNotFound_ShouldReturn404ProblemDetail() throws Exception {
        UUID id = UUID.randomUUID();
        when(documentService.retry(id)).thenThrow(new NotFoundException("Document not found with id: " + id));

        mockMvc.perform(post(BASE_URL + "/retry", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }

    @Test
    @DisplayName("POST /api/v1/documents/{id}/retry - 409 Conflict when document is not in ERROR")
    void retryDocument_WhenConflict_ShouldReturn409ProblemDetail() throws Exception {
        UUID id = UUID.randomUUID();
        when(documentService.retry(id)).thenThrow(new ConflictException("Only a document with ERROR status can be retried"));

        mockMvc.perform(post(BASE_URL + "/retry", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Only a document with ERROR status can be retried"));
    }
}
