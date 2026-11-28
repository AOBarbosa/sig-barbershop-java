package br.ufrn.sigbarbershop.http;

/** Thin endpoint handler: no business rules, only translation to and from services. */
@FunctionalInterface
public interface Handler {
    Response handle(Request request) throws Exception;
}
