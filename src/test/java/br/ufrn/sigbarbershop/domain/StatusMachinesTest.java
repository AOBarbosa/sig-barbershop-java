package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StatusMachinesTest {

    private static final AppointmentStatus AG = AppointmentStatus.AGENDADO;
    private static final AppointmentStatus EX = AppointmentStatus.EM_EXECUCAO;
    private static final AppointmentStatus CO = AppointmentStatus.CONCLUIDO;
    private static final AppointmentStatus CA = AppointmentStatus.CANCELADO;

    @Test
    void appointmentFullTable() {
        for (AppointmentStatus from : AppointmentStatus.values()) {
            Set<AppointmentStatus> allowed = EnumSet.noneOf(AppointmentStatus.class);
            if (from == AG) {
                allowed = EnumSet.of(EX, CA);
            } else if (from == EX) {
                allowed = EnumSet.of(CO, CA);
            }
            for (AppointmentStatus to : AppointmentStatus.values()) {
                assertEquals(allowed.contains(to), from.canTransitionTo(to), from + " -> " + to);
            }
        }
    }

    @Test
    void appointmentTerminalAndOpen() {
        assertEquals(false, AG.isTerminal());
        assertEquals(false, EX.isTerminal());
        assertEquals(true, CO.isTerminal());
        assertEquals(true, CA.isTerminal());
        for (AppointmentStatus s : AppointmentStatus.values()) {
            assertEquals(!s.isTerminal(), s.isOpen());
        }
    }

    @Test
    void saleFullTable() {
        SaleStatus ab = SaleStatus.ABERTA;
        SaleStatus pa = SaleStatus.PAGA;
        SaleStatus ca = SaleStatus.CANCELADA;
        SaleStatus es = SaleStatus.ESTORNADA;
        for (SaleStatus from : SaleStatus.values()) {
            Set<SaleStatus> allowed = EnumSet.noneOf(SaleStatus.class);
            if (from == ab) {
                allowed = EnumSet.of(pa, ca);
            } else if (from == pa) {
                allowed = EnumSet.of(es);
            }
            for (SaleStatus to : SaleStatus.values()) {
                assertEquals(allowed.contains(to), from.canTransitionTo(to), from + " -> " + to);
            }
        }
    }

    @Test
    void saleTerminalAndOpen() {
        assertEquals(false, SaleStatus.ABERTA.isTerminal());
        assertEquals(false, SaleStatus.PAGA.isTerminal());
        assertEquals(true, SaleStatus.CANCELADA.isTerminal());
        assertEquals(true, SaleStatus.ESTORNADA.isTerminal());
        assertEquals(true, SaleStatus.ABERTA.isOpen());
        assertEquals(false, SaleStatus.PAGA.isOpen());
    }

    @Test
    void selfTransitionsAreRejected() {
        for (AppointmentStatus s : AppointmentStatus.values()) {
            assertEquals(false, s.canTransitionTo(s));
        }
        for (SaleStatus s : SaleStatus.values()) {
            assertEquals(false, s.canTransitionTo(s));
        }
    }

    @Test
    void paymentMethodsMatchDatabaseEnum() {
        assertEquals("[DINHEIRO, PIX, CARTAO_CREDITO, CARTAO_DEBITO, OUTRO]",
                java.util.Arrays.toString(PaymentMethod.values()));
    }
}
