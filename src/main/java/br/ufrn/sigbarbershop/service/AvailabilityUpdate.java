package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.DayOfWeekPt;
import java.time.LocalTime;

/**
 * Partial update of an availability ({@code DisponibilidadeUpdate}): {@code null} = not sent. Every
 * column is {@code NOT NULL}, so there is nothing to clear.
 */
public record AvailabilityUpdate(/*@ nullable @*/ Integer barberId, /*@ nullable @*/ DayOfWeekPt day,
                                 /*@ nullable @*/ LocalTime start, /*@ nullable @*/ LocalTime end,
                                 /*@ nullable @*/ Boolean active) {
}
