package com.medsupply.supplier_service.controller;

import com.medsupply.supplier_service.dto.response.SupplierDocumentResponse;
import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.UsState;
import com.medsupply.supplier_service.security.RequestIdentity;
import com.medsupply.supplier_service.service.SupplierDocumentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/suppliers/documents")
public class SupplierDocumentController {

    private final SupplierDocumentService supplierDocumentService;

    public SupplierDocumentController(SupplierDocumentService supplierDocumentService) {
        this.supplierDocumentService = supplierDocumentService;
    }

    @GetMapping
    public ResponseEntity<List<SupplierDocumentResponse>> list(HttpServletRequest request) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierDocumentService.listMyDocuments(identity));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SupplierDocumentResponse> upload(
            HttpServletRequest request,
            @RequestParam("file") MultipartFile file,
            @RequestParam("documentType") DocumentType documentType,
            @RequestParam(value = "jurisdiction", required = false) UsState jurisdiction,
            @RequestParam(value = "documentNumber", required = false) String documentNumber,
            @RequestParam(value = "issueDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate issueDate,
            @RequestParam(value = "expiryDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(supplierDocumentService.upload(
                identity, file, documentType, jurisdiction, documentNumber, issueDate, expiryDate));
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<Void> delete(
            HttpServletRequest request, @PathVariable UUID documentId) {
        RequestIdentity identity = RequestIdentity.from(request);
        supplierDocumentService.deleteMyDocument(identity, documentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{documentId}/download")
    public ResponseEntity<byte[]> download(
            HttpServletRequest request, @PathVariable UUID documentId) {
        RequestIdentity identity = RequestIdentity.from(request);
        SupplierDocumentService.DownloadedDocument download =
                supplierDocumentService.download(identity, documentId);

        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.originalFilename())
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(download.content());
    }
}
