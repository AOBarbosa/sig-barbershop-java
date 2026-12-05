package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Customer;
import br.ufrn.sigbarbershop.domain.Person;

/** {@code {cliente, pessoa}} of {@code POST /clientes/completo}. */
public record CustomerPersonView(Customer customer, Person person) {
}
