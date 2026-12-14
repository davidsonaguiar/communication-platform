package com.davidsonaguiar.orderservice.api.controller;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessagePatchRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.orderservice.api.filter.TmfFieldSelector;
import com.davidsonaguiar.orderservice.service.CommunicationOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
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
    private final TmfFieldSelector fieldSelector;

    @PostMapping
    public ResponseEntity<CommunicationMessageResponse> createCommunicationMessage(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CommunicationMessageRequest request) {

        CommunicationMessageResponse response = orderService.createMessage(request, idempotencyKey);
        return ResponseEntity
                .created(URI.create(response.href()))
                .body(response);
    }

    @GetMapping
    public ResponseEntity<Object> listCommunicationMessages(
            @RequestParam(required = false) CommunicationState state,
            @RequestParam(required = false) MessageType messageType,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String fields,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20") int limit) {

        Page<CommunicationMessageResponse> page = orderService.searchMessages(
                state, messageType, priority, offset, limit
        );

        List<CommunicationMessageResponse> items = page.getContent();
        Object body = fieldSelector.applyFields(items, fields);

        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(page.getTotalElements()))
                .header("X-Result-Count", String.valueOf(items.size()))
                .body(body);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Object> getCommunicationMessageById(
            @PathVariable UUID id,
            @RequestParam(required = false) String fields) {

        CommunicationMessageResponse response = orderService.getById(id);
        return ResponseEntity.ok(fieldSelector.applyFields(response, fields));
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

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCommunicationMessage(@PathVariable UUID id) {
        orderService.deleteMessage(id);
        return ResponseEntity.noContent().build();
    }
}