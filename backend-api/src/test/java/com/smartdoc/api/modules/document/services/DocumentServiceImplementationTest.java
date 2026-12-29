package com.smartdoc.api.modules.document.services;


import com.smartdoc.api.common.exceptions.BadRequestException;
import com.smartdoc.api.common.exceptions.ConflictException;
import com.smartdoc.api.common.exceptions.NotFoundException;
import com.smartdoc.api.modules.document.entities.Document;
import com.smartdoc.api.modules.document.enums.DocumentStatus;
import com.smartdoc.api.modules.document.enums.DocumentType;
import com.smartdoc.api.modules.document.events.DocumentUploadedEvent;
import com.smartdoc.api.modules.document.mappers.DocumentMapper;
import com.smartdoc.api.modules.document.repositories.DocumentRepository;
import com.smartdoc.api.modules.document.storage.FileStorage;
import com.smartdoc.api.modules.document.validators.UploadValidator;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class DocumentServiceImplementationTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private UploadValidator uploadValidator;

    @Mock
    private FileStorage fileStorage;

    @Mock
    private ApplicationEventPublisher publisher;

    @InjectMocks
    private DocumentServiceImplementation documentServiceImplementation;

    @Test
    @DisplayName("S1: Should throw ConflictException and never delete when document status is PROCESSING")
    void deleteById_whenDocumentIsProcessing_throwsConflictExceptionAndNeverDeletes() {
        // 1. ARRANGE
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setStatus(DocumentStatus.PROCESSING);

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));


        // 2. ACT
        Assertions.assertThrows(ConflictException.class, () -> documentServiceImplementation.deleteById(documentId));

        //3. ASSERT

        verify(documentRepository,never()).delete(any(Document.class));
        verify(documentRepository,never()).deleteById(any());
    }

    @Test
    @DisplayName("S2: Should throw NotFoundException and repository delete is never called")
    void deleteById_whenDocumentIsNotFound_throwsNotFoundException() {
        // 1. ARRANGE
        UUID documentId = UUID.randomUUID();
        when(documentRepository.findById(documentId)).thenReturn(Optional.empty());

        //2. ACT
        Assertions.assertThrows(NotFoundException.class, () -> documentServiceImplementation.deleteById(documentId));

        //3. ASSERT
        verify(documentRepository,never()).delete(any(Document.class));
        verify(documentRepository,never()).deleteById(any());
    }


    @Test
    @DisplayName("S3: Should not throw any exception and delete document with READY status")
    void deleteById_whenDocumentIsReady_deletesSuccessfully() {
        // 1. ARRANGE
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setStatus(DocumentStatus.READY);

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));

        // 2. ACT
        Assertions.assertDoesNotThrow(() -> documentServiceImplementation.deleteById(documentId));

        //3. ASSERT
        verify(documentRepository).delete(document);

    }


    @Test
    @DisplayName("S4: Should not throw any exception and delete document with ERROR status")
    void deleteById_whenDocumentIsError_deletesSuccessfully() {
        // 1. ARRANGE
        UUID documentId = UUID.randomUUID();
        Document document = new Document();
        document.setId(documentId);
        document.setStatus(DocumentStatus.ERROR);

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));

        // 2. ACT
        Assertions.assertDoesNotThrow(() -> documentServiceImplementation.deleteById(documentId));

        //3. ASSERT
        verify(documentRepository).delete(document);

    }

    @ParameterizedTest
    @ValueSource(strings = {"hacker", "storageKey"})
    @DisplayName("S5: Should reject sorting by a field that is unknown or not exposed, without querying")
    void findAll_whenSortIsNotAllowed_throwsBadRequestAndNeverQueries(String property) {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("createdAt").and(Sort.by(property)));

        BadRequestException exception = Assertions.assertThrows(BadRequestException.class,
                () -> documentServiceImplementation.findAllByStatusAndType(null, null, pageable));

        Assertions.assertTrue(exception.getMessage().contains(property));
        verifyNoInteractions(documentRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"createdAt", "title"})
    @DisplayName("S6: Should pass an allowed sort through to the repository")
    void findAll_whenSortIsAllowed_queriesWithSamePageable(String property) {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(property));
        when(documentRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(Page.empty());

        documentServiceImplementation.findAllByStatusAndType(null, null, pageable);

        verify(documentRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    @DisplayName("S7: Should store nothing when the upload is invalid")
    void upload_whenFileIsInvalid_neverTouchesDiskOrDatabase() {
        MockMultipartFile file = pdf();
        when(uploadValidator.validate(file, "title")).thenThrow(new BadRequestException("File is empty"));

        Assertions.assertThrows(BadRequestException.class, () -> documentServiceImplementation.upload(file, "title"));

        verifyNoInteractions(fileStorage, documentRepository, publisher);
    }

    @Test
    @DisplayName("S8: Should store the file first, then insert a PROCESSING document, then publish the event")
    void upload_whenFileIsValid_storesInsertsAndPublishesInOrder() {
        MockMultipartFile file = pdf();
        UUID documentId = UUID.randomUUID();
        stubSuccessfulUpload(documentId);

        documentServiceImplementation.upload(file, "  Báo cáo  ");

        ArgumentCaptor<Document> document = ArgumentCaptor.forClass(Document.class);
        InOrder inOrder = inOrder(fileStorage, documentRepository, publisher);
        inOrder.verify(fileStorage).save(any());
        inOrder.verify(documentRepository).saveAndFlush(document.capture());
        inOrder.verify(publisher).publishEvent(
                new DocumentUploadedEvent(documentId, "storage-key", DocumentType.PDF, "report.pdf"));

        Document inserted = document.getValue();
        Assertions.assertAll(
                () -> Assertions.assertEquals("Báo cáo", inserted.getTitle()),
                () -> Assertions.assertEquals("report.pdf", inserted.getFileName()),
                () -> Assertions.assertEquals("storage-key", inserted.getStorageKey()),
                () -> Assertions.assertEquals(DocumentType.PDF, inserted.getDocType()),
                () -> Assertions.assertEquals("application/pdf", inserted.getContentType()),
                () -> Assertions.assertEquals(file.getSize(), inserted.getFileSize()),
                () -> Assertions.assertEquals(DocumentStatus.PROCESSING, inserted.getStatus())
        );
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("S9: Should use the file name as title when no title is given")
    void upload_whenTitleIsBlank_usesFileName(String title) {
        stubSuccessfulUpload(UUID.randomUUID());

        documentServiceImplementation.upload(pdf(), title);

        ArgumentCaptor<Document> document = ArgumentCaptor.forClass(Document.class);
        verify(documentRepository).saveAndFlush(document.capture());
        Assertions.assertEquals("report.pdf", document.getValue().getTitle());
    }

    private void stubSuccessfulUpload(UUID documentId) {
        when(uploadValidator.validate(any(), any())).thenReturn(DocumentType.PDF);
        when(fileStorage.save(any())).thenReturn("storage-key");
        when(documentRepository.saveAndFlush(any(Document.class))).thenAnswer(invocation -> {
            Document document = invocation.getArgument(0);
            document.setId(documentId);
            return document;
        });
    }

    private static MockMultipartFile pdf() {
        return new MockMultipartFile("file", "report.pdf", "application/octet-stream", "%PDF-1.7".getBytes());
    }

}
