package com.coworkhub.presentation.controller;

import com.coworkhub.business.service.BookingService;
import com.coworkhub.config.StandardErrors;
import com.coworkhub.persistence.entity.BookingStatus;
import com.coworkhub.presentation.dto.BookingRequest;
import com.coworkhub.presentation.dto.BookingResponse;
import com.coworkhub.presentation.dto.BookingServiceRequest;
import com.coworkhub.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reservas")
@Tag(name = "Reservas", description = "Crear, consultar, modificar servicios, confirmar, cancelar y completar reservas")
@SecurityRequirement(name = "bearerAuth")
@StandardErrors
public class BookingController {

    private static final String STAFF = "hasAnyRole('ADMIN','RECEPTIONIST')";
    private static final String STAFF_OR_OWNER = STAFF + " or @ownership.isOwnBooking(authentication, #id)";

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea la reserva con sus servicios y devuelve el costo calculado",
            description = "ADMIN y RECEPTIONIST reservan a nombre de un miembro (memberId). Un MEMBER solo reserva a su nombre.")
    public BookingResponse create(@Valid @RequestBody BookingRequest request, Authentication authentication) {
        Long memberId;
        if (CurrentUser.isStaff(authentication)) {
            if (request.memberId() == null) {
                throw new com.coworkhub.business.exception.BadRequestException("memberId es obligatorio");
            }
            memberId = request.memberId();
        } else {
            memberId = CurrentUser.memberId(authentication)
                    .orElseThrow(() -> new AccessDeniedException("El usuario no es un miembro"));
            if (request.memberId() != null && !request.memberId().equals(memberId)) {
                throw new AccessDeniedException("Un miembro solo puede reservar a su nombre");
            }
        }
        return bookingService.create(request, memberId);
    }

    @GetMapping("/{id}")
    @PreAuthorize(STAFF_OR_OWNER)
    @Operation(summary = "Consulta una reserva (MEMBER: solo si es suya)")
    public BookingResponse get(@PathVariable Long id) {
        return bookingService.findById(id);
    }

    @GetMapping
    @Operation(summary = "Lista reservas con filtros ?miembroId= ?salaId=&fecha= ?estado= (MEMBER: solo las suyas)")
    public List<BookingResponse> list(@RequestParam(required = false) Long miembroId,
                                      @RequestParam(required = false) Long salaId,
                                      @RequestParam(required = false)
                                      @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                      @RequestParam(required = false) BookingStatus estado,
                                      Authentication authentication) {
        Long effectiveMemberId = miembroId;
        if (!CurrentUser.isStaff(authentication)) {
            Long own = CurrentUser.memberId(authentication)
                    .orElseThrow(() -> new AccessDeniedException("El usuario no es un miembro"));
            if (miembroId != null && !miembroId.equals(own)) {
                throw new AccessDeniedException("Un miembro solo consulta sus reservas");
            }
            effectiveMemberId = own;
        }
        return bookingService.search(effectiveMemberId, salaId, fecha, estado);
    }

    @PostMapping("/{id}/servicios")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(STAFF_OR_OWNER)
    @Operation(summary = "Agrega un servicio a una reserva PENDING y recalcula el costo")
    public BookingResponse addService(@PathVariable Long id, @Valid @RequestBody BookingServiceRequest request) {
        return bookingService.addService(id, request);
    }

    @DeleteMapping("/{id}/servicios/{servicioId}")
    @PreAuthorize(STAFF_OR_OWNER)
    @Operation(summary = "Quita un servicio de una reserva PENDING. Responde 200 sin cuerpo")
    public ResponseEntity<Void> removeService(@PathVariable Long id, @PathVariable Long servicioId) {
        bookingService.removeService(id, servicioId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/confirmar")
    @PreAuthorize(STAFF)
    @Operation(summary = "Confirma una reserva PENDING (ADMIN, RECEPTIONIST)")
    public BookingResponse confirm(@PathVariable Long id) {
        return bookingService.confirm(id);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize(STAFF_OR_OWNER)
    @Operation(summary = "Cancela aplicando RN-08 y devuelve el cargo",
            description = "24 h o más: sin cargo. Entre 24 h y 2 h: 50 % del costo de la sala. Menos de 2 h: 409.")
    public BookingResponse cancel(@PathVariable Long id) {
        return bookingService.cancel(id);
    }

    @PostMapping("/{id}/completar")
    @PreAuthorize(STAFF)
    @Operation(summary = "Marca una reserva CONFIRMED como completada (ADMIN, RECEPTIONIST)")
    public BookingResponse complete(@PathVariable Long id) {
        return bookingService.complete(id);
    }
}
