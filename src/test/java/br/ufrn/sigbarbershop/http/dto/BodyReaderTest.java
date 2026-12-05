package br.ufrn.sigbarbershop.http.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.sigbarbershop.domain.Money;
import br.ufrn.sigbarbershop.domain.PaymentMethod;
import br.ufrn.sigbarbershop.domain.Percentage;
import br.ufrn.sigbarbershop.http.ValidationException;
import br.ufrn.sigbarbershop.http.dto.BodyReader.Bound;
import br.ufrn.sigbarbershop.http.json.JsonParser;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** #31: the Pydantic-like reader (lax coercion, error format, every error collected). */
class BodyReaderTest {

    static BodyReader reader(String json) {
        return new BodyReader(JsonParser.parse(json));
    }

    /** Runs {@code read} and returns the single error it produced. */
    static Map<String, Object> error(String json, Consumer<BodyReader> read) {
        BodyReader r = reader(json);
        read.accept(r);
        ValidationException e = assertThrows(ValidationException.class, r::finish);
        assertEquals(1, e.errors().size(), e.errors().toString());
        return e.errors().get(0);
    }

    static void assertError(Map<String, Object> e, String type, String field) {
        assertEquals(type, e.get("type"), e.toString());
        assertEquals(List.of("body", field), e.get("loc"));
    }

    // ---- body shape ----

    @Test
    void missingBodyAndNonObjectBody() {
        ValidationException missing = assertThrows(ValidationException.class, () -> new BodyReader(null).finish());
        assertEquals("missing", missing.errors().get(0).get("type"));
        assertEquals(List.of("body"), missing.errors().get(0).get("loc"));

        ValidationException list = assertThrows(ValidationException.class, () -> reader("[1, 2]").finish());
        assertEquals("model_attributes_type", list.errors().get(0).get("type"));
        assertEquals(List.of(1L, 2L), list.errors().get(0).get("input"));
    }

    @Test
    void missingFieldReportsTheWholeBodyAsInput() {
        Map<String, Object> e = error("{\"x\": 1}", r -> r.requiredString("nome", 1, 100));
        assertError(e, "missing", "nome");
        assertEquals("Field required", e.get("msg"));
        assertEquals(Map.of("x", 1L), e.get("input"));
    }

    @Test
    void everyErrorIsCollected() {
        BodyReader r = reader("{\"nome\": \"\", \"idade\": \"x\", \"ativo\": \"talvez\"}");
        r.requiredString("nome", 1, 100);
        r.requiredInt("idade", Bound.NONE);
        r.boolOrDefault("ativo", true);
        r.requiredString("email", 1, 100);
        ValidationException e = assertThrows(ValidationException.class, r::finish);
        assertEquals(List.of("string_too_short", "int_parsing", "bool_parsing", "missing"),
                e.errors().stream().map(m -> m.get("type")).toList());
    }

    // ---- strings ----

    @Test
    void strings() {
        assertEquals("Ana", reader("{\"nome\": \"Ana\"}").requiredString("nome", 1, 100));
        Map<String, Object> shortE = error("{\"nome\": \"\"}", r -> r.requiredString("nome", 1, 100));
        assertError(shortE, "string_too_short", "nome");
        assertEquals("String should have at least 1 character", shortE.get("msg"));
        assertEquals("String should have at least 6 characters",
                error("{\"s\": \"12345\"}", r -> r.requiredString("s", 6, 72)).get("msg"));
        assertEquals("String should have at most 3 characters",
                error("{\"s\": \"abcd\"}", r -> r.requiredString("s", 0, 3)).get("msg"));
        assertError(error("{\"s\": 5}", r -> r.requiredString("s", 0, 3)), "string_type", "s");
        assertEquals("ação", reader("{\"s\": \"ação\"}").requiredString("s", 0, 4), "counts characters, not bytes");
        assertNull(reader("{\"s\": null}").optionalString("s", 0, 3));
        assertNull(reader("{}").optionalString("s", 0, 3));
    }

    // ---- integers (lax) ----

    @Test
    void laxIntegers() {
        assertEquals(5, reader("{\"n\": 5}").requiredInt("n", Bound.NONE));
        assertEquals(5, reader("{\"n\": \"5\"}").requiredInt("n", Bound.NONE), "from string");
        assertEquals(5, reader("{\"n\": 5.0}").requiredInt("n", Bound.NONE), "from integral float");
        assertError(error("{\"n\": 5.5}", r -> r.requiredInt("n", Bound.NONE)), "int_from_float", "n");
        assertError(error("{\"n\": \"x\"}", r -> r.requiredInt("n", Bound.NONE)), "int_parsing", "n");
        assertError(error("{\"n\": true}", r -> r.requiredInt("n", Bound.NONE)), "int_type", "n");
        assertError(error("{\"n\": null}", r -> r.requiredInt("n", Bound.NONE)), "int_type", "n");
        assertError(error("{\"n\": 99999999999}", r -> r.requiredInt("n", Bound.NONE)), "int_parsing", "n");
    }

    @Test
    void integerBounds() {
        Map<String, Object> gt = error("{\"n\": 0}", r -> r.requiredInt("n", Bound.GT0));
        assertError(gt, "greater_than", "n");
        assertEquals("Input should be greater than 0", gt.get("msg"));
        assertError(error("{\"n\": -1}", r -> r.requiredInt("n", Bound.GE0)), "greater_than_equal", "n");
        assertEquals(0, reader("{\"n\": 0}").requiredInt("n", Bound.GE0));
        assertEquals(7, reader("{}").intOrDefault("n", Bound.GE0, 7));
    }

    // ---- booleans (lax) ----

    @Test
    void laxBooleans() {
        for (String yes : List.of("true", "1", "\"true\"", "\"1\"", "\"yes\"", "\"on\"", "\"Y\"")) {
            assertTrue(reader("{\"b\": " + yes + "}").boolOrDefault("b", false), yes);
        }
        for (String no : List.of("false", "0", "\"false\"", "\"0\"", "\"no\"", "\"off\"")) {
            assertFalse(reader("{\"b\": " + no + "}").boolOrDefault("b", true), no);
        }
        assertError(error("{\"b\": \"talvez\"}", r -> r.boolOrDefault("b", true)), "bool_parsing", "b");
        assertError(error("{\"b\": 2}", r -> r.boolOrDefault("b", true)), "bool_parsing", "b");
        assertError(error("{\"b\": null}", r -> r.boolOrDefault("b", true)), "bool_type", "b");
        assertTrue(reader("{}").boolOrDefault("b", true), "default");
    }

    // ---- money and commission ----

    @Test
    void money() {
        assertEquals(Money.ofCents(3550), reader("{\"p\": 35.5}").requiredMoney("p"));
        assertEquals(Money.ofCents(3550), reader("{\"p\": \"35.50\"}").requiredMoney("p"), "from string");
        assertEquals(Money.ofCents(3500), reader("{\"p\": 35}").requiredMoney("p"));
        assertEquals(Money.ofCents(3556), reader("{\"p\": 35.555}").requiredMoney("p"), "rounded like DECIMAL(10,2)");
        assertError(error("{\"p\": -1}", r -> r.requiredMoney("p")), "greater_than_equal", "p");
        assertError(error("{\"p\": \"abc\"}", r -> r.requiredMoney("p")), "decimal_parsing", "p");
        assertError(error("{\"p\": 100000000}", r -> r.requiredMoney("p")), "decimal_max_digits", "p");
        assertError(error("{\"p\": true}", r -> r.requiredMoney("p")), "decimal_type", "p");
    }

    @Test
    void strictMoneyForTheDiscount() {
        assertEquals(Money.zero(), reader("{}").strictMoneyOrZero("desconto"), "default 0.00");
        assertEquals(Money.ofCents(1050), reader("{\"desconto\": 10.5}").strictMoneyOrZero("desconto"));
        assertEquals(Money.ofCents(1000), reader("{\"desconto\": 10.000}").strictMoneyOrZero("desconto"), "trailing zeros");
        Map<String, Object> places = error("{\"desconto\": 1.234}", r -> r.strictMoneyOrZero("desconto"));
        assertError(places, "decimal_max_places", "desconto");
        assertEquals("Decimal input should have no more than 2 decimal places", places.get("msg"));
    }

    @Test
    void commission() {
        assertEquals(Percentage.ofHundredths(4000), reader("{\"c\": 40}").optionalPercentage("c"));
        assertEquals(Percentage.ofHundredths(1250), reader("{\"c\": \"12.5\"}").optionalPercentage("c"));
        assertEquals(Percentage.ofHundredths(3333), reader("{\"c\": 33.333}").optionalPercentage("c"), "DECIMAL(5,2)");
        assertNull(reader("{\"c\": null}").optionalPercentage("c"));
        assertError(error("{\"c\": -1}", r -> r.optionalPercentage("c")), "greater_than_equal", "c");
        assertError(error("{\"c\": 1000}", r -> r.optionalPercentage("c")), "less_than_equal", "c");
        assertError(error("{\"c\": \"x\"}", r -> r.optionalPercentage("c")), "float_parsing", "c");
    }

    // ---- dates and times ----

    @Test
    void datesAndTimes() {
        assertEquals(LocalDate.of(1990, 3, 15), reader("{\"d\": \"1990-03-15\"}").optionalDate("d"));
        assertError(error("{\"d\": \"15/03/1990\"}", r -> r.optionalDate("d")), "date_from_datetime_parsing", "d");
        assertError(error("{\"d\": \"2026-02-30\"}", r -> r.optionalDate("d")), "date_from_datetime_parsing", "d");

        assertEquals(LocalTime.of(8, 0), reader("{\"t\": \"08:00\"}").requiredTime("t"));
        assertEquals(LocalTime.of(8, 0, 30), reader("{\"t\": \"08:00:30\"}").requiredTime("t"));
        assertError(error("{\"t\": \"25:00\"}", r -> r.requiredTime("t")), "time_parsing", "t");
        assertError(error("{\"t\": 800}", r -> r.requiredTime("t")), "time_type", "t");
    }

    @Test
    void laxDateTimes() {
        LocalDateTime nine = LocalDateTime.of(2026, 6, 10, 9, 0);
        assertEquals(nine, reader("{\"t\": \"2026-06-10T09:00\"}").requiredDateTime("t"), "frontend format, no seconds");
        assertEquals(nine, reader("{\"t\": \"2026-06-10 09:00:00\"}").requiredDateTime("t"));
        assertEquals(nine, reader("{\"t\": \"2026-06-10T09:00:00Z\"}").requiredDateTime("t"), "zone suffix dropped");
        assertEquals(nine, reader("{\"t\": \"2026-06-10T09:00:00-03:00\"}").requiredDateTime("t"));
        assertEquals(nine.withNano(123_000_000), reader("{\"t\": \"2026-06-10T09:00:00.123\"}").requiredDateTime("t"));
        assertEquals(LocalDateTime.of(2026, 6, 10, 0, 0), reader("{\"t\": \"2026-06-10\"}").requiredDateTime("t"), "date only");
        assertError(error("{\"t\": \"amanha\"}", r -> r.requiredDateTime("t")), "datetime_from_date_parsing", "t");
    }

    // ---- enums and extra fields ----

    @Test
    void enumsUseTheLiteralMessage() {
        assertEquals(PaymentMethod.PIX, reader("{\"f\": \"PIX\"}").requiredEnum("f", PaymentMethod.class));
        Map<String, Object> e = error("{\"f\": \"pix\"}", r -> r.requiredEnum("f", PaymentMethod.class));
        assertError(e, "literal_error", "f");
        assertEquals("Input should be 'DINHEIRO', 'PIX', 'CARTAO_CREDITO', 'CARTAO_DEBITO' or 'OUTRO'", e.get("msg"));
    }

    @Test
    void extraFields() {
        Map<String, Object> e = error("{\"a\": 1, \"b\": 2}", r -> r.forbidExtra(Set.of("a")));
        assertError(e, "extra_forbidden", "b");
        assertEquals("Extra inputs are not permitted", e.get("msg"));
        assertEquals(2L, e.get("input"));
    }

    // ---- tri-state ----

    @Test
    void absentNullAndValueAreDifferent() {
        BodyReader r = reader("{\"email\": null, \"nome\": \"Ana\"}");
        Patch<String> email = r.patchString("email", 0, 100);
        Patch<String> nome = r.patchString("nome", 1, 100);
        Patch<String> cpf = r.patchString("cpf", 0, 14);
        r.finish();

        assertTrue(email.isSent() && email.isNull());
        assertNull(email.applyTo("old@email.com"), "null is written");
        assertTrue(nome.hasValue());
        assertEquals("Ana", nome.applyTo("Bia"));
        assertFalse(cpf.isSent());
        assertEquals("111", cpf.applyTo("111"), "absent keeps the stored value");
        assertEquals(Patch.absent(), cpf);
        assertEquals(Patch.ofNull(), email);
        assertEquals(Patch.of("Ana"), nome);
    }
}
