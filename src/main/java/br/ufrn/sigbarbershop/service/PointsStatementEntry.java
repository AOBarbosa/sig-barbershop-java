package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.PointsMovement;

/**
 * One line of the points statement ({@code GET /clientes/{id}/pontos/historico}), in the format
 * the original frontend expects (decision D5/N2 = c): the HTTP layer serializes
 * {@code id_historico} (= movement id, also kept as {@code id_movimentacao}), {@code
 * tipo_movimentacao} in lower case ({@code "acumulo"} / {@code "resgate"}) and {@code descricao}.
 *
 * @param movement    the stored movement
 * @param kind        {@code "acumulo"} for ACUMULA, {@code "resgate"} for USA
 * @param description human-readable origin, e.g. {@code "Venda #3"} or {@code "Atendimento #5"}
 */
public record PointsStatementEntry(PointsMovement movement, String kind, String description) {
}
