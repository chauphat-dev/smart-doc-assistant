package com.smartdoc.api.modules.document.services;

import com.smartdoc.api.common.exceptions.BadRequestException;
import com.smartdoc.api.common.exceptions.ConflictException;
import com.smartdoc.api.common.exceptions.NotFoundException;
import com.smartdoc.api.modules.document.entities.Document;
import com.smartdoc.api.modules.document.enums.DocumentStatus;
import com.smartdoc.api.modules.document.enums.DocumentType;
import com.smartdoc.api.modules.document.events.DocumentDeletedEvent;
import com.smartdoc.api.modules.document.events.DocumentUploadedEvent;
import com.smartdoc.api.modules.document.mappers.DocumentMapper;
import com.smartdoc.api.modules.document.records.DocumentResponse;
import com.smartdoc.api.modules.document.records.DocumentSummary;
import com.smartdoc.api.modules.document.repositories.DocumentRepository;
import com.smartdoc.api.modules.document.repositories.specifications.DocumentSpec;
import com.smartdoc.api.modules.document.storage.FileStorage;
import com.smartdoc.api.modules.document.storage.StorageException;
import com.smartdoc.api.modules.document.validators.UploadValidator;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DocumentServiceImplementation implements DocumentService {

    private static final List<String> SORTABLE_FIELDS = List.of("createdAt", "title");

    private final DocumentRepository documentRepository;
    private final DocumentMapper documentMapper;
    private final UploadValidator uploadValidator;
    private final FileStorage fileStorage;
    private final ApplicationEventPublisher publisher;


    public DocumentServiceImplementation(DocumentRepository documentRepository, DocumentMapper documentMapper, UploadValidator uploadValidator, FileStorage fileStorage, ApplicationEventPublisher publisher) {
        this.documentRepository = documentRepository;
        this.documentMapper = documentMapper;
        this.uploadValidator = uploadValidator;
        this.fileStorage = fileStorage;
        this.publisher = publisher;
    }

    @Transactional(readOnly = true)
    @Override
    public DocumentResponse findById(UUID id) {
        return documentRepository.findById(id)
                .map(documentMapper::toDocumentResponse)
                .orElseThrow(() -> new NotFoundException("Document not found with id: " + id));
    }

    @Transactional(readOnly = true)
    @Override
    public Page<DocumentSummary> findAllByStatusAndType(DocumentType documentType, DocumentStatus documentStatus, Pageable pageable){
        validateSort(pageable.getSort());
        Specification<Document> spec= DocumentSpec.filterBy(documentType, documentStatus);
        return documentRepository.findAll(spec, pageable).map(documentMapper::toDocumentSummary);
    };

    @Transactional
    @Override
    public void deleteById(UUID id) {
        // Check and delete in one statement, so the status cannot change in between.
        Optional<String> storageKey= documentRepository.deleteIfNotProcessing(id);
        if (storageKey.isPresent()) {
            publisher.publishEvent(new DocumentDeletedEvent(id,storageKey.get()));
            return;
        }

        if (documentRepository.existsById(id)) {
            throw new ConflictException("Cannot delete document with PROCESSING status");
        }
        throw new NotFoundException("Document not found with id: " + id);
    }

    private static void validateSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new BadRequestException("Cannot sort by '" + order.getProperty()
                        + "'. Allowed fields: " + String.join(", ", SORTABLE_FIELDS));
            }
        }
    }

    @Transactional
    @Override
    public DocumentResponse upload(MultipartFile file, String title) {
        DocumentType type = uploadValidator.validate(file, title);
        String fileName = file.getOriginalFilename();

        // File first, row second: if the insert fails, only an invisible orphan file is left behind.
        String storageKey = store(file);
        Document document = documentRepository.saveAndFlush(Document.builder()
                .title(title == null || title.isBlank() ? fileName : title.strip())
                .fileName(fileName)
                .storageKey(storageKey)
                .docType(type)
                .contentType(type == DocumentType.PDF ? MediaType.APPLICATION_PDF_VALUE : MediaType.TEXT_PLAIN_VALUE)
                .fileSize(file.getSize())
                .status(DocumentStatus.PROCESSING)
                .build());

        publisher.publishEvent(new DocumentUploadedEvent(document.getId(), storageKey, type, fileName));
        return documentMapper.toDocumentResponse(document);
    }

    @Transactional
    @Override
    public DocumentResponse retry(UUID id) {
        // Update before reading, so the document below is loaded with its new status.
        if (documentRepository.markProcessing(id, LocalDateTime.now()) == 0) {
            if (documentRepository.existsById(id)) {
                throw new ConflictException("Only a document with ERROR status can be retried");
            }
            throw new NotFoundException("Document not found with id: " + id);
        }

        Document document = documentRepository.findById(id).orElseThrow();
        publisher.publishEvent(new DocumentUploadedEvent(
                id, document.getStorageKey(), document.getDocType(), document.getFileName()));
        return documentMapper.toDocumentResponse(document);
    }

    private String store(MultipartFile file) {
        try (InputStream content = file.getInputStream()) {
            return fileStorage.save(content);
        } catch (IOException e) {
            throw new StorageException("Cannot read uploaded file", e);
        }
    }
}