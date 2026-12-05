package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import java.time.LocalDateTime;

/**
 * Partial update of an appointment ({@code AtendimentoUpdate}, {@code PUT /atendimentos/{id}}):
 * {@code null} = not sent; {@code clear*} = sent as {@code null} (nullable columns only). A
 * {@code status} goes through the state machine and the points credit, like the PATCH (fix P2).
 */
public record AppointmentUpdate(/*@ nullable @*/ Integer clientId, /*@ nullable @*/ Integer barberId,
                                /*@ nullable @*/ LocalDateTime start,
                                /*@ nullable @*/ LocalDateTime end, boolean clearEnd,
                                /*@ nullable @*/ AppointmentStatus status,
                                /*@ nullable @*/ String notes, boolean clearNotes) {

    /** Nothing sent. */
    public static AppointmentUpdate none() {
        return new AppointmentUpdate(null, null, null, null, false, null, null, false);
    }
}
