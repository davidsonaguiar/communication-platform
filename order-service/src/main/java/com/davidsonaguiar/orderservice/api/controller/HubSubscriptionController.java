package com.davidsonaguiar.orderservice.api.controller;

import com.davidsonaguiar.common.tmf681.dto.EventSubscriptionRequest;
import com.davidsonaguiar.common.tmf681.dto.EventSubscriptionResponse;
import com.davidsonaguiar.orderservice.api.exception.ResourceNotFoundException;
import com.davidsonaguiar.orderservice.api.validation.HubQueryValidator;
import com.davidsonaguiar.orderservice.domain.entity.EventSubscriptionEntity;
import com.davidsonaguiar.orderservice.domain.repository.EventSubscriptionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@RestController
@RequestMapping("/tmf-api/communicationManagement/v4/hub")
@RequiredArgsConstructor
@Tag(name = "EventSubscription (/hub)", description = "Registro e remoção de listeners de webhooks para eventos TMF681")
public class HubSubscriptionController {

    private final EventSubscriptionRepository subscriptionRepository;

    @Operation(
            summary = "Registrar listener de eventos TMF681",
            description = "Permite registrar um listener de webhook para receber eventos de criação, alteração de estado e exclusão de mensagens. O campo 'query' permite filtrar por 'state' (ex.: 'state=failed' ou 'state=completed') e/ou 'eventType' (ex.: 'eventType=CommunicationMessageDeleteEvent')."
    )
    @PostMapping
    public ResponseEntity<EventSubscriptionResponse> registerListener(
            @Valid @RequestBody EventSubscriptionRequest request) {

        HubQueryValidator.validate(request.query());

        UUID id = UUID.randomUUID();
        EventSubscriptionEntity entity = EventSubscriptionEntity.builder()
                .id(id)
                .callback(request.callback())
                .query(request.query())
                .active(true)
                .createdAt(OffsetDateTime.now(ZoneOffset.UTC))
                .build();

        subscriptionRepository.save(entity);

        EventSubscriptionResponse response = new EventSubscriptionResponse(
                entity.getId(), entity.getCallback(), entity.getQuery()
        );

        return ResponseEntity
                .created(URI.create("/tmf-api/communicationManagement/v4/hub/" + id))
                .body(response);
    }

    @Operation(
            summary = "Remover listener de eventos TMF681",
            description = "Permite remover um listener de webhook previamente registrado. O ID do listener deve ser informado na URL."
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> unregisterListener(@PathVariable UUID id) {
        if (!subscriptionRepository.existsById(id)) {
            throw new ResourceNotFoundException("Subscription não encontrada: " + id);
        }
        subscriptionRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}