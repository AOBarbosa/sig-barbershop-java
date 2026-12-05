package br.ufrn.sigbarbershop.service;

import java.time.LocalDate;

/** Data of a new person ({@code PessoaCreate}); format rules are validated by the HTTP DTOs. */
public record PersonData(String name, /*@ nullable @*/ String cpf, /*@ nullable @*/ String email,
                         /*@ nullable @*/ LocalDate birthDate, boolean admin) {
}
