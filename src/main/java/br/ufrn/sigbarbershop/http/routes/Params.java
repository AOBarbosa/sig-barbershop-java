package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.http.Request;
import br.ufrn.sigbarbershop.http.ValidationException;
import br.ufrn.sigbarbershop.service.PersonData;
import br.ufrn.sigbarbershop.http.dto.PessoaDtos.PessoaFields;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

/** Query parameters and small DTO conversions shared by the modules. */
final class Params {

    private Params() {
    }

    /**
     * Required query datetime, lax like Pydantic: {@code 2026-06-10T09:00:00}, without seconds, with
     * a space, with an offset (kept as local time, like a naive datetime) or a plain date (midnight).
     */
    static LocalDateTime requiredDateTime(Request request, String name) {
        String raw = request.requiredQuery(name).trim();
        try {
            return LocalDateTime.parse(raw.replace(' ', 'T'));
        } catch (DateTimeException ignored) {
            // try the other accepted forms
        }
        try {
            return OffsetDateTime.parse(raw.replace(' ', 'T')).toLocalDateTime();
        } catch (DateTimeException ignored) {
            // try a plain date
        }
        try {
            return LocalDate.parse(raw).atStartOfDay();
        } catch (DateTimeException e) {
            throw new ValidationException("datetime_from_date_parsing", List.of("query", name),
                    "Input should be a valid datetime or date, invalid character in year", raw);
        }
    }

    static PersonData person(PessoaFields p) {
        return new PersonData(p.nome(), p.cpf(), p.email(), p.dataNascimento(), p.admin());
    }
}
