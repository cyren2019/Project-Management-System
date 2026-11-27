package com.company.pms.attachment.controller;

import com.company.pms.attachment.dto.AttachmentDownload;
import com.company.pms.attachment.dto.AttachmentDto;
import com.company.pms.attachment.service.AttachmentService;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class AttachmentController {

    private final AttachmentService attachmentService;

    @PostMapping("/api/milestones/{milestoneId}/attachments")
    public AttachmentDto upload(@PathVariable Long milestoneId,
                                @RequestParam("file") MultipartFile file) {
        return attachmentService.upload(milestoneId, file);
    }

    @GetMapping("/api/attachments/{id}/download")
    public ResponseEntity<InputStreamResource> download(@PathVariable Long id) {
        AttachmentDownload download = attachmentService.download(id);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.fileName(), StandardCharsets.UTF_8)
                .build();
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(download.contentType());
        } catch (Exception ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(mediaType)
                .contentLength(download.sizeBytes())
                .body(new InputStreamResource(download.stream()));
    }

    @DeleteMapping("/api/attachments/{id}")
    public void delete(@PathVariable Long id) {
        attachmentService.delete(id);
    }
}
