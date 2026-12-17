package com.davidsonaguiar.orderservice.api.controller;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessagePatchRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.orderservice.api.filter.TmfFieldSelector;
import com.davidsonaguiar.orderservice.service.CommunicationOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "CommunicationMessage", description = "Ciclo de vida, agendamento, cancelamento e consulta de mensagens TMF681")
public class CommunicationMessageController {

    private final CommunicationOrderService orderService;
    private final TmfFieldSelector fieldSelector;

    @Operation(
            summary = "Criar solicitação de comunicação",
            description = "Persiste a mensagem em state='initial' e grava os eventos no Outbox. Aceita agendamento futuro via scheduledSendTime e anexos Base64/URL."
    )
    @PostMapping
    public ResponseEntity<CommunicationMessageResponse> createCommunicationMessage(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CommunicationMessageRequest request) {

        CommunicationMessageResponse response = orderService.createMessage(request, idempotencyKey);
        return ResponseEntity
                .created(URI.create(response.href()))
                .body(response);
    }

    @Operation(
            summary = "Reprocessar mensagem com falha",
            description = "Reativa uma mensagem em estado 'failed', limpa failureReason/failedAt, incrementa retryCount e enfileira um novo comando de despacho no outbox."
    )
    @PostMapping("/{id}/retry")
    public ResponseEntity<CommunicationMessageResponse> retryCommunicationMessage(
            @PathVariable UUID id) {

        CommunicationMessageResponse response = orderService.retryFailedMessage(id);
        return ResponseEntity.accepted().body(response);
    }

    @Operation(
            summary = "Listar mensagens com paginação e filtros TMF681",
            description = "Suporta filtros por state, messageType e priority, seleção de campos (?fields=id,state,sendTime) e retorna X-Total-Count e X-Result-Count."
    )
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


    @Operation(
            summary = "Consultar mensagem por ID",
            description = "Retorna a mensagem TMF681 correspondente ao ID informado. Suporta seleção de campos (?fields=id,state,sendTime)."
    )
    @GetMapping("/{id}")
    public ResponseEntity<Object> getCommunicationMessageById(
            @PathVariable UUID id,
            @RequestParam(required = false) String fields) {

        CommunicationMessageResponse response = orderService.getById(id);
        return ResponseEntity.ok(fieldSelector.applyFields(response, fields));
    }

    @Operation(
            summary = "Cancelar ou reagendar mensagem (JSON Merge Patch)",
            description = "Permite alterar state para 'cancelled' ou atualizar scheduledSendTime enquanto a mensagem ainda estiver em 'initial'."
    )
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

    @Operation(
            summary = "Excluir mensagem finalizada",
            description = "Remove mensagens em estado 'completed', 'failed' ou 'cancelled' e dispara CommunicationMessageDeleteEvent no /hub."
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCommunicationMessage(@PathVariable UUID id) {
        orderService.deleteMessage(id);
        return ResponseEntity.noContent().build();
    }
}