package br.ufrn.sigbarbershop.repository.memory;

import java.util.TreeMap;

/**
 * Snapshot of an in-memory table with generated ids: a copy of the rows and the last id given
 * (the AUTO_INCREMENT counter also rolls back, so a rolled-back insert does not consume an id).
 */
public record TableState<V>(TreeMap<Integer, V> rows, int lastId) {
}
