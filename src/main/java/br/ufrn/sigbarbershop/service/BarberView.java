package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Barber;
import br.ufrn.sigbarbershop.domain.Person;

/**
 * A barber with its person ({@code {barbeiro, pessoa}} of the {@code /completo} routes). Hiding the
 * commission from non-admins is done by the HTTP layer ({@code ResponseMasking}).
 */
public record BarberView(Barber barber, Person person) {
}
