package com.davidsonaguiar.orderservice.api.controller;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessagePatchRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.orderservice.service.CommunicationOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(CommunicationOrderService.BASE_PATH)
@RequiredArgsConstructor
public class CommunicationMessageController {

    private final CommunicationOrderService orderService;

    @PostMapping
    public ResponseEntity<CommunicationMessageResponse> createCommunicationMessage(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CommunicationMessageRequest request) {

        CommunicationMessageResponse response = orderService.createMessage(request, idempotencyKey);
        return ResponseEntity
                .created(URI.create(response.href()))
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CommunicationMessageResponse> retrieveCommunicationMessage(@PathVariable UUID id) {
        return ResponseEntity.ok(orderService.getById(id));
    }

    @GetMapping
    public ResponseEntity<List<CommunicationMessageResponse>> listCommunicationMessages(
            @RequestParam(required = false) CommunicationState state,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {

        return ResponseEntity.ok(orderService.listMessages(state, offset, limit));
    }

    @PatchMapping(
            value = "/{id}",
            consumes = {"application/merge-patch+json", MediaType.APPLICATION_JSON_VALUE},
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<CommunicationMessageResponse> patchCommunicationMessage(
            @PathVariable UUID id,
            @RequestBody CommunicationMessagePatchRequest patchRequest) {
        return ResponseEntity.ok(orderService.patchMessage(id, patchRequest));
    }
}