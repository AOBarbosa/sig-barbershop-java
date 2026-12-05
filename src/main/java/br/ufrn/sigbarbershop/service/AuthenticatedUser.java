package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Person;
import br.ufrn.sigbarbershop.domain.Role;

/** Logged-in person and the role derived now ({@code UsuarioAtual}). */
public record AuthenticatedUser(Person person, Role role) {
}
