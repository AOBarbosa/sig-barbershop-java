package br.ufrn.sigbarbershop.service;

import java.time.LocalDate;

/**
 * Partial update of a person ({@code PessoaUpdate}, {@code exclude_unset=True}): {@code null} = field
 * not sent; the {@code clear*} flags mean the field was sent as {@code null} (the column is set to
 * NULL). The HTTP layer maps its tri-state wrapper to this command.
 */
public record PersonUpdate(/*@ nullable @*/ String name,
                           /*@ nullable @*/ String cpf, boolean clearCpf,
                           /*@ nullable @*/ String email, boolean clearEmail,
                           /*@ nullable @*/ LocalDate birthDate, boolean clearBirthDate,
                           /*@ nullable @*/ Boolean admin) {

    /** Nothing sent. */
    public static PersonUpdate none() {
        return new PersonUpdate(null, null, false, null, false, null, false, null);
    }

    /** True when at least one field was sent. */
    public boolean changesAnything() {
        return name != null || cpf != null || clearCpf || email != null || clearEmail
                || birthDate != null || clearBirthDate || admin != null;
    }
}
