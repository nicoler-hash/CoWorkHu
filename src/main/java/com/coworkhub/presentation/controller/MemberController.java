package com.coworkhub.presentation.controller;

import com.coworkhub.business.exception.BadRequestException;
import com.coworkhub.business.service.ConsumptionService;
import com.coworkhub.business.service.MemberService;
import com.coworkhub.config.StandardErrors;
import com.coworkhub.persistence.entity.MemberStatus;
import com.coworkhub.presentation.dto.ConsumptionResponse;
import com.coworkhub.presentation.dto.MemberCreateRequest;
import com.coworkhub.presentation.dto.MemberResponse;
import com.coworkhub.presentation.dto.MemberUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping("/api/miembros")
@Tag(name = "Miembros", description = "Gestión de miembros (RF-02) y consumo mensual (RF-10)")
@SecurityRequirement(name = "bearerAuth")
@StandardErrors
public class MemberController {

    private static final String STAFF = "hasAnyRole('ADMIN','RECEPTIONIST')";

    private final MemberService memberService;
    private final ConsumptionService consumptionService;

    public MemberController(MemberService memberService, ConsumptionService consumptionService) {
        this.memberService = memberService;
        this.consumptionService = consumptionService;
    }

    @GetMapping
    @PreAuthorize(STAFF)
    @Operation(summary = "Lista miembros, con filtros opcionales ?nombre= y ?estado= (ADMIN, RECEPTIONIST)")
    public List<MemberResponse> list(@RequestParam(required = false) String nombre,
                                     @RequestParam(required = false) MemberStatus estado) {
        return memberService.search(nombre, estado);
    }

    @GetMapping("/{id}")
    @PreAuthorize(STAFF + " or @ownership.isOwnMember(authentication, #id)")
    @Operation(summary = "Consulta un miembro (MEMBER: solo el suyo)")
    public MemberResponse get(@PathVariable Long id) {
        return memberService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(STAFF)
    @Operation(summary = "Registra un miembro y su usuario (rol MEMBER) a la vez")
    public MemberResponse create(@Valid @RequestBody MemberCreateRequest request) {
        return memberService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize(STAFF)
    @Operation(summary = "Actualiza nombre, email y plan")
    public MemberResponse update(@PathVariable Long id, @Valid @RequestBody MemberUpdateRequest request) {
        return memberService.update(id, request);
    }

    @PatchMapping("/{id}/suspender")
    @PreAuthorize(STAFF)
    @Operation(summary = "Suspende un miembro (no podrá reservar, RN-05)")
    public MemberResponse suspend(@PathVariable Long id) {
        return memberService.suspend(id);
    }

    @PatchMapping("/{id}/activar")
    @PreAuthorize(STAFF)
    @Operation(summary = "Reactiva un miembro")
    public MemberResponse activate(@PathVariable Long id) {
        return memberService.activate(id);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(STAFF)
    @Operation(summary = "Elimina un miembro sin reservas. Responde 200 sin cuerpo")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        memberService.delete(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/consumo")
    @PreAuthorize(STAFF + " or @ownership.isOwnMember(authentication, #id)")
    @Operation(summary = "Consumo del mes: horas incluidas, usadas, restantes y excedentes (?mes=yyyy-MM)")
    public ConsumptionResponse consumption(@PathVariable Long id, @RequestParam String mes) {
        try {
            return consumptionService.getConsumption(id, YearMonth.parse(mes));
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("El parámetro mes debe tener el formato yyyy-MM");
        }
    }
}
