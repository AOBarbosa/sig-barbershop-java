package br.ufrn.sigbarbershop.domain;

import java.time.DayOfWeek;

/** Day of week with the Portuguese names used by the database ENUM and the API. */
public enum DayOfWeekPt {
    SEGUNDA(DayOfWeek.MONDAY),
    TERCA(DayOfWeek.TUESDAY),
    QUARTA(DayOfWeek.WEDNESDAY),
    QUINTA(DayOfWeek.THURSDAY),
    SEXTA(DayOfWeek.FRIDAY),
    SABADO(DayOfWeek.SATURDAY),
    DOMINGO(DayOfWeek.SUNDAY);

    private final /*@ spec_public @*/ DayOfWeek javaDay;

    DayOfWeekPt(DayOfWeek javaDay) {
        this.javaDay = javaDay;
    }

    //@ public normal_behavior
    //@   ensures \result == javaDay;
    //@ spec_pure
    public DayOfWeek toJava() {
        return javaDay;
    }

    //@ requires day != null;
    //@ ensures \result.toJava() == day;
    //@ pure
    public static DayOfWeekPt from(DayOfWeek day) {
        for (DayOfWeekPt d : values()) {
            if (d.javaDay == day) {
                return d;
            }
        }
        throw new IllegalStateException("unreachable: " + day);
    }
}
