package br.ufrn.sigbarbershop.http.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JsonTest {

    enum Dia { SEGUNDA }

    @Test
    void parsesAllTypesKeepingKeyOrder() {
        Object o = JsonParser.parse(" {\"b\":1,\"a\":[true,false,null,\"x\",2.5,-3,1e2],\"c\":{}} ");
        Map<?, ?> m = assertInstanceOf(Map.class, o);
        assertEquals(List.of("b", "a", "c"), new ArrayList<>(m.keySet()));
        assertEquals(1L, m.get("b"));
        List<?> a = (List<?>) m.get("a");
        assertEquals(Boolean.TRUE, a.get(0));
        assertNull(a.get(2));
        assertEquals(new BigDecimal("2.5"), a.get(4));
        assertEquals(-3L, a.get(5));
        assertEquals(new BigDecimal("1e2"), a.get(6));
    }

    @Test
    void parsesEscapesAndSurrogatePairs() {
        assertEquals("a\"b\\c/\n\t\u00e9", JsonParser.parse("\"a\\\"b\\\\c\\/\\n\\t\\u00e9\""));
        assertEquals("\uD83D\uDE00", JsonParser.parse("\"\\ud83d\\ude00\""));
        assertEquals("ção", JsonParser.parse("\"ção\""));
    }

    @Test
    void bigIntegerFallsBackToBigDecimal() {
        assertEquals(new BigDecimal("99999999999999999999"), JsonParser.parse("99999999999999999999"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "[1,]", "{\"a\":1,}", "{\"a\"}", "{a:1}", "[1 2]", "01", "1.", "-", ".5",
            "1e", "\"abc", "\"\\x\"", "\"\\u12\"", "\"\\ud83d\"", "\"\\ude00\"", "\"\\ud83dx\"", "tru", "nul",
            "{} x", "\"a\nb\"", "'a'", "+1"})
    void rejectsInvalidInput(String bad) {
        assertThrows(JsonParseException.class, () -> JsonParser.parse(bad));
    }

    @Test
    void errorCarriesPosition() {
        JsonParseException e = assertThrows(JsonParseException.class, () -> JsonParser.parse("[1, x]"));
        assertEquals(4, e.position());
    }

    @Test
    void rejectsExcessiveNesting() {
        String deep = "[".repeat(1000) + "]".repeat(1000);
        assertThrows(JsonParseException.class, () -> JsonParser.parse(deep));
    }

    @Test
    void writesPydanticFormats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("preco", new BigDecimal("35"));
        m.put("desconto", new BigDecimal("0.5"));
        m.put("comissao", 40.0);
        m.put("comissao2", 12.5);
        m.put("comissao3", 33.33);
        m.put("id", 5);
        m.put("admin", true);
        m.put("nasc", LocalDate.of(1990, 3, 15));
        m.put("inicio", LocalTime.of(8, 0));
        m.put("quando", LocalDateTime.of(2026, 6, 10, 9, 0));
        m.put("dia", Dia.SEGUNDA);
        m.put("nada", null);
        assertEquals("{\"preco\":\"35.00\",\"desconto\":\"0.50\",\"comissao\":40.0,\"comissao2\":12.5,"
                + "\"comissao3\":33.33,\"id\":5,\"admin\":true,\"nasc\":\"1990-03-15\","
                + "\"inicio\":\"08:00:00\",\"quando\":\"2026-06-10T09:00:00\",\"dia\":\"SEGUNDA\","
                + "\"nada\":null}", JsonWriter.write(m));
    }

    @Test
    void writerPreservesInsertionOrderAndEscapes() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("z", "a\"b\n\u0001");
        m.put("a", List.of(1, 2));
        assertEquals("{\"z\":\"a\\\"b\\n\\u0001\",\"a\":[1,2]}", JsonWriter.write(m));
    }

    @Test
    void floatEdgeCases() {
        assertEquals("0.0", JsonWriter.write(0.0));
        assertEquals("100.0", JsonWriter.write(100.0));
        assertEquals("0.1", JsonWriter.write(0.1));
        assertThrows(IllegalArgumentException.class, () -> JsonWriter.write(Double.NaN));
    }

    @Test
    void rejectsUnsupportedTypes() {
        assertThrows(IllegalArgumentException.class, () -> JsonWriter.write(new Object()));
    }

    @Test
    void roundTrip() {
        String json = "{\"nome\":\"José \\\"Zé\\\"\",\"itens\":[{\"q\":1},{\"q\":2}],\"x\":null,\"ok\":true}";
        assertEquals(json, JsonWriter.write(JsonParser.parse(json)));
    }
}
