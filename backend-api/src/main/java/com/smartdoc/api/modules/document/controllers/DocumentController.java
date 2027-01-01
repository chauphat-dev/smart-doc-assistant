package com.smartdoc.api.modules.document.controllers;


import com.smartdoc.api.modules.document.enums.DocumentStatus;
import com.smartdoc.api.modules.document.enums.DocumentType;
import com.smartdoc.api.modules.document.records.DocumentResponse;
import com.smartdoc.api.modules.document.records.DocumentSummary;
import com.smartdoc.api.modules.document.services.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @GetMapping("/{id}")
    public ResponseEntity<DocumentResponse> getDocumentById(@PathVariable UUID id) {
        return ResponseEntity.ok(documentService.findById(id));
    }

    @GetMapping
    public ResponseEntity<Page<DocumentSummary>> getDocsByStatusAndType(
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(required = false)DocumentType docType,
            @PageableDefault(sort = "createdAt",direction = Sort.Direction.DESC) Pageable pageable
            ) {
        return ResponseEntity.ok(documentService.findAllByStatusAndType(docType,status, pageable));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocumentById(@PathVariable UUID id) {
        documentService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String title) {
        return accepted(documentService.upload(file, title));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<DocumentResponse> retryDocument(@PathVariable UUID id) {
        return accepted(documentService.retry(id));
    }

    private static ResponseEntity<DocumentResponse> accepted(DocumentResponse response) {
        URI location = MvcUriComponentsBuilder.fromController(DocumentController.class)
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.accepted().location(location).body(response);
    }

}

