package br.ufrn.sigbarbershop.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DomainExceptionTest {

    @Test
    void eachExceptionHasItsStatusAndKeepsTheMessage() {
        assertEquals(404, new NotFoundException(DomainMessages.CLIENT_NOT_FOUND).status());
        assertEquals(409, new ConflictException(DomainMessages.CPF_TAKEN).status());
        assertEquals(422, new BusinessRuleException(DomainMessages.LOYALTY_XOR).status());
        assertEquals(403, new ForbiddenException(DomainMessages.ADMIN_ONLY).status());
        assertEquals(401, new UnauthorizedException(DomainMessages.NOT_AUTHENTICATED).status());

        DomainException e = new NotFoundException("Cliente nao encontrado");
        assertEquals("Cliente nao encontrado", e.detail());
        assertEquals("Cliente nao encontrado", e.getMessage());
    }

    @Test
    void allExceptionsAreDomainExceptions() {
        assertTrue(new NotFoundException("x") instanceof DomainException);
        assertTrue(new ConflictException("x") instanceof DomainException);
        assertTrue(new BusinessRuleException("x") instanceof DomainException);
        assertTrue(new ForbiddenException("x") instanceof DomainException);
        assertTrue(new UnauthorizedException("x") instanceof DomainException);
    }

    @Test
    void catalogMessagesAreAsciiNonBlankAndUnique() throws IllegalAccessException {
        Set<String> seen = new HashSet<>();
        int count = 0;
        for (Field f : DomainMessages.class.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || f.getType() != String.class) {
                continue;
            }
            String msg = (String) f.get(null);
            assertFalse(msg.isBlank(), f.getName());
            assertTrue(msg.chars().allMatch(c -> c < 128), f.getName() + " must be ASCII");
            assertTrue(seen.add(msg), f.getName() + " is duplicated");
            count++;
        }
        assertEquals(51, count);
    }

    @Test
    void keyMessagesMatchTheOriginalApi() {
        assertEquals("Cliente nao encontrado", DomainMessages.CLIENT_NOT_FOUND);
        assertEquals("Horario indisponivel para este barbeiro", DomainMessages.SLOT_UNAVAILABLE);
        assertEquals("Horario fora da disponibilidade do barbeiro", DomainMessages.OUTSIDE_AVAILABILITY);
        assertEquals("Pessoa sem papel de acesso definido", DomainMessages.NO_ROLE);
    }
}
