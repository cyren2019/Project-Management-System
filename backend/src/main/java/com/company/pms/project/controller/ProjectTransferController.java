package com.company.pms.project.controller;

import com.company.pms.project.dto.AcceptTransferRequest;
import com.company.pms.project.dto.CreateTransferRequest;
import com.company.pms.project.dto.RejectTransferRequest;
import com.company.pms.project.dto.TransferRequestDto;
import com.company.pms.project.service.ProjectTransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ProjectTransferController {

    private final ProjectTransferService transferService;

    @PostMapping("/api/projects/{projectId}/transfer-requests")
    public TransferRequestDto request(@PathVariable Long projectId,
                                      @Valid @RequestBody CreateTransferRequest request) {
        return transferService.request(projectId, request);
    }

    @GetMapping("/api/projects/{projectId}/transfer-requests/pending")
    public TransferRequestDto pending(@PathVariable Long projectId) {
        return transferService.pending(projectId);
    }

    @PostMapping("/api/transfer-requests/{id}/accept")
    public TransferRequestDto accept(@PathVariable Long id,
                                     @Valid @RequestBody AcceptTransferRequest request) {
        return transferService.accept(id, request);
    }

    @PostMapping("/api/transfer-requests/{id}/reject")
    public TransferRequestDto reject(@PathVariable Long id,
                                     @RequestBody(required = false) RejectTransferRequest request) {
        return transferService.reject(id, request);
    }

    @PostMapping("/api/transfer-requests/{id}/cancel")
    public TransferRequestDto cancel(@PathVariable Long id) {
        return transferService.cancel(id);
    }
}
