package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.BusinessRuleException;
import br.ufrn.sigbarbershop.domain.DomainMessages;
import br.ufrn.sigbarbershop.domain.LoyaltyRule;
import br.ufrn.sigbarbershop.domain.MovementType;
import br.ufrn.sigbarbershop.domain.NotFoundException;
import br.ufrn.sigbarbershop.domain.PointsLedger;
import br.ufrn.sigbarbershop.domain.PointsMovement;
import br.ufrn.sigbarbershop.domain.Sale;
import br.ufrn.sigbarbershop.repository.AppointmentRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import br.ufrn.sigbarbershop.repository.SaleRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Points of a client (routes #21, #22) and redemption (decision D3 = A, additive route
 * {@code POST /clientes/{id}/pontos/resgates}). "Client only sees their own points" is checked by
 * the HTTP layer with {@code AccessPolicy}. Every operation runs in a transaction.
 */
public final class PointsService {

    private final /*@ spec_public @*/ TransactionRunner tx;
    private final /*@ spec_public @*/ CustomerRepository customers;
    private final /*@ spec_public @*/ PointsMovementRepository movements;
    private final /*@ spec_public @*/ LoyaltyRuleRepository rules;
    private final /*@ spec_public @*/ SaleRepository sales;
    private final /*@ spec_public @*/ AppointmentRepository appointments;
    private final /*@ spec_public @*/ Clock clock;

    public PointsService(TransactionRunner tx, CustomerRepository customers, PointsMovementRepository movements,
                         LoyaltyRuleRepository rules, SaleRepository sales, AppointmentRepository appointments,
                         Clock clock) {
        this.tx = tx;
        this.customers = customers;
        this.movements = movements;
        this.rules = rules;
        this.sales = sales;
        this.appointments = appointments;
        this.clock = clock;
    }

    /** {@code GET /clientes/{id}/pontos}: {@code saldo = Σ ACUMULA − Σ USA}; 404 "Cliente nao encontrado". */
    //@ public normal_behavior
    //@   requires customers.exists(clientId);
    //@   ensures \result >= 0;
    //@ also
    //@ public exceptional_behavior
    //@   requires !customers.exists(clientId);
    //@   signals_only NotFoundException;
    public long balance(int clientId) {
        return tx.<Long>inTransaction(() -> {
            requireClient(clientId);
            return ledger(clientId).balance();
        });
    }

    /** {@code GET /clientes/{id}/pontos/historico}: newest first, in the frontend format (D5/N2 = c). */
    //@ public normal_behavior
    //@   requires customers.exists(clientId);
    //@   ensures \result != null;
    //@ also
    //@ public exceptional_behavior
    //@   requires !customers.exists(clientId);
    //@   signals_only NotFoundException;
    public List<PointsStatementEntry> statement(int clientId) {
        return tx.inTransaction(() -> {
            requireClient(clientId);
            List<PointsStatementEntry> out = new ArrayList<>();
            for (PointsMovement m : movements.findByClient(clientId)) {
                out.add(new PointsStatementEntry(m, kind(m.type()), description(m)));
            }
            return out;
        });
    }

    /**
     * Redemption (D3 = A): spends the {@code pontos_uso} of rule {@code ruleId}, recording a USA
     * movement whose origin is a sale <b>or</b> an appointment of the same client (D1 = A).
     * 404 client / rule / origin; 422 rule not redeemable (inactive or cost 0), origin of another
     * client or not exactly one origin, balance below the cost ("Saldo de pontos insuficiente").
     */
    //@ public normal_behavior
    //@   requires customers.exists(clientId) && rules.exists(ruleId);
    //@   requires (saleId == null) != (appointmentId == null);
    //@   ensures \result.type() == MovementType.USA && \result.clientId() == clientId && \result.id() > 0;
    //@ also
    //@ public exceptional_behavior
    //@   requires !customers.exists(clientId) || !rules.exists(ruleId);
    //@   signals_only NotFoundException;
    public PointsMovement redeem(int clientId, int ruleId, /*@ nullable @*/ Integer saleId,
                                 /*@ nullable @*/ Integer appointmentId) {
        return tx.inTransaction(() -> {
            requireClient(clientId);
            LoyaltyRule rule = rules.findById(ruleId);
            if (rule == null) {
                throw new NotFoundException(DomainMessages.LOYALTY_NOT_FOUND);
            }
            if (!rule.isRedeemable()) {
                throw new BusinessRuleException(DomainMessages.LOYALTY_NOT_REDEEMABLE);
            }
            checkOrigin(clientId, saleId, appointmentId);
            ledger(clientId).redeem(rule.pointsToRedeem());
            LocalDateTime now = LocalDateTime.now(clock);
            PointsMovement usa = saleId != null
                    ? PointsMovement.forSale(clientId, saleId, ruleId, rule.pointsToRedeem(), MovementType.USA, now)
                    : PointsMovement.forAppointment(clientId, appointmentId, ruleId, rule.pointsToRedeem(),
                            MovementType.USA, now);
            movements.save(usa);
            return usa;
        });
    }

    private void requireClient(int clientId) {
        if (!customers.exists(clientId)) {
            throw new NotFoundException(DomainMessages.CLIENT_NOT_FOUND);
        }
    }

    private PointsLedger ledger(int clientId) {
        return PointsLedger.of(movements.findByClient(clientId).toArray(new PointsMovement[0]));
    }

    /** Exactly one origin, existing (404) and belonging to the client (422). */
    private void checkOrigin(int clientId, /*@ nullable @*/ Integer saleId, /*@ nullable @*/ Integer appointmentId) {
        if ((saleId == null) == (appointmentId == null)) {
            throw new BusinessRuleException(DomainMessages.REDEEM_ORIGIN_MISMATCH);
        }
        if (saleId != null) {
            Sale sale = sales.findById(saleId);
            if (sale == null) {
                throw new NotFoundException(DomainMessages.SALE_NOT_FOUND);
            }
            if (sale.clientId() != clientId) {
                throw new BusinessRuleException(DomainMessages.REDEEM_ORIGIN_MISMATCH);
            }
        } else {
            Appointment appointment = appointments.findById(appointmentId);
            if (appointment == null) {
                throw new NotFoundException(DomainMessages.APPOINTMENT_NOT_FOUND);
            }
            if (appointment.clientId() != clientId) {
                throw new BusinessRuleException(DomainMessages.REDEEM_ORIGIN_MISMATCH);
            }
        }
    }

    /** N2 = c: lower-case kind expected by the frontend. */
    static String kind(MovementType type) {
        return type == MovementType.ACUMULA ? "acumulo" : "resgate";
    }

    static String description(PointsMovement m) {
        return m.saleId() > 0 ? "Venda #" + m.saleId() : "Atendimento #" + m.appointmentId();
    }
}
