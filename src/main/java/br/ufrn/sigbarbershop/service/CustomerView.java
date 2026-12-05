package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Customer;

/** A customer with its points balance ({@code ClienteResponse.saldo_pontos = Σ ACUMULA − Σ USA}). */
public record CustomerView(Customer customer, long pointsBalance) {
}
