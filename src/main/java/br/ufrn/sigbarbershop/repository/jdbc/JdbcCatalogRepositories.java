package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.domain.PriceHistory;
import br.ufrn.sigbarbershop.domain.Product;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;
import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;
import br.ufrn.sigbarbershop.repository.ProductRepository;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * Services ({@code SERVICO} + {@code HISTORICO_SERVICO}) and products ({@code PRODUTO} +
 * {@code HISTORICO_PRODUTO}). The history is loaded in {@code id_historico} order; saving it
 * inserts the new entries ({@code id == 0}) and closes the old ones ({@code data_fim},
 * {@code ativo}). Deleting an item also deletes its history (decision D5/N3).
 */
public final class JdbcCatalogRepositories {

    private JdbcCatalogRepositories() {
    }

    /** {@link ServiceOfferingRepository} over {@code SERVICO} and {@code HISTORICO_SERVICO}. */
    public static final class Services extends JdbcSupport implements ServiceOfferingRepository {

        public Services(JdbcTransactionRunner db) {
            super(db);
        }

        private static ServiceOffering map(ResultSet rs) throws SQLException {
            ServiceOffering s = new ServiceOffering(rs.getString("nome"), rs.getBoolean("ativo"));
            s.assignId(rs.getInt("id_servico"));
            return s;
        }

        private static ServicePriceEntry entry(ResultSet rs) throws SQLException {
            ServicePriceEntry e = new ServicePriceEntry(date(rs, "data_inicio"), date(rs, "data_fim"),
                    rs.getBoolean("ativo"), money(rs, "preco"), rs.getInt("duracao_em_minutos"),
                    rs.getInt("pontos_gerados"));
            e.assignId(rs.getInt("id_historico"));
            return e;
        }

        @Override
        public /*@ nullable @*/ ServiceOffering findById(int id) {
            return one("SELECT id_servico, nome, ativo FROM SERVICO WHERE id_servico = ?", Services::map, id);
        }

        @Override
        public boolean exists(int id) {
            return any("SELECT 1 FROM SERVICO WHERE id_servico = ?", id);
        }

        @Override
        public List<ServiceOffering> findAll() {
            return list("SELECT id_servico, nome, ativo FROM SERVICO ORDER BY nome, id_servico", Services::map);
        }

        @Override
        public void save(ServiceOffering service) {
            service.assignId(insert("INSERT INTO SERVICO (nome, ativo) VALUES (?, ?)", service.name(), service.active()));
        }

        @Override
        public void update(ServiceOffering service) {
            update("UPDATE SERVICO SET nome = ?, ativo = ? WHERE id_servico = ?",
                    service.name(), service.active(), service.id());
        }

        @Override
        public void delete(int id) {
            db.<Integer>withConnection(c -> {
                update(c, "DELETE FROM HISTORICO_SERVICO WHERE SERVICO_id_servico = ?", id);
                return update(c, "DELETE FROM SERVICO WHERE id_servico = ?", id);
            });
        }

        @Override
        public PriceHistory<ServicePriceEntry> priceHistory(int serviceId) {
            return PriceHistory.of(list("SELECT id_historico, preco, duracao_em_minutos, pontos_gerados, data_inicio,"
                    + " data_fim, ativo FROM HISTORICO_SERVICO WHERE SERVICO_id_servico = ? ORDER BY id_historico",
                    Services::entry, serviceId));
        }

        @Override
        public void savePriceHistory(int serviceId, PriceHistory<ServicePriceEntry> history) {
            db.<Void>withConnection(c -> {
                for (ServicePriceEntry e : history.entries()) {
                    if (e.id() == 0) {
                        e.assignId(insert(c, "INSERT INTO HISTORICO_SERVICO (SERVICO_id_servico, preco,"
                                + " duracao_em_minutos, pontos_gerados, data_inicio, data_fim, ativo)"
                                + " VALUES (?, ?, ?, ?, ?, ?, ?)", serviceId, e.price(), e.durationMinutes(),
                                e.points(), e.startDate(), e.endDate(), e.active()));
                    } else {
                        update(c, "UPDATE HISTORICO_SERVICO SET data_fim = ?, ativo = ? WHERE id_historico = ?",
                                e.endDate(), e.active(), e.id());
                    }
                }
                return null;
            });
        }
    }

    /** {@link ProductRepository} over {@code PRODUTO} and {@code HISTORICO_PRODUTO}. */
    public static final class Products extends JdbcSupport implements ProductRepository {

        public Products(JdbcTransactionRunner db) {
            super(db);
        }

        private static Product map(ResultSet rs) throws SQLException {
            Product p = new Product(rs.getString("nome"), rs.getString("categoria"), rs.getBoolean("ativo"));
            p.assignId(rs.getInt("id_produto"));
            return p;
        }

        private static ProductPriceEntry entry(ResultSet rs) throws SQLException {
            ProductPriceEntry e = new ProductPriceEntry(date(rs, "data_inicio"), date(rs, "data_fim"),
                    rs.getBoolean("ativo"), money(rs, "preco_venda"), money(rs, "preco_custo"),
                    rs.getInt("pontos_gerados"));
            e.assignId(rs.getInt("id_historico"));
            return e;
        }

        @Override
        public /*@ nullable @*/ Product findById(int id) {
            return one("SELECT id_produto, nome, categoria, ativo FROM PRODUTO WHERE id_produto = ?", Products::map, id);
        }

        @Override
        public boolean exists(int id) {
            return any("SELECT 1 FROM PRODUTO WHERE id_produto = ?", id);
        }

        @Override
        public List<Product> findAll() {
            return list("SELECT id_produto, nome, categoria, ativo FROM PRODUTO ORDER BY nome, id_produto",
                    Products::map);
        }

        @Override
        public void save(Product product) {
            product.assignId(insert("INSERT INTO PRODUTO (nome, categoria, ativo) VALUES (?, ?, ?)",
                    product.name(), product.category(), product.active()));
        }

        @Override
        public void update(Product product) {
            update("UPDATE PRODUTO SET nome = ?, categoria = ?, ativo = ? WHERE id_produto = ?",
                    product.name(), product.category(), product.active(), product.id());
        }

        @Override
        public void delete(int id) {
            db.<Integer>withConnection(c -> {
                update(c, "DELETE FROM HISTORICO_PRODUTO WHERE PRODUTO_id_produto = ?", id);
                return update(c, "DELETE FROM PRODUTO WHERE id_produto = ?", id);
            });
        }

        @Override
        public PriceHistory<ProductPriceEntry> priceHistory(int productId) {
            return PriceHistory.of(list("SELECT id_historico, preco_venda, preco_custo, pontos_gerados, data_inicio,"
                    + " data_fim, ativo FROM HISTORICO_PRODUTO WHERE PRODUTO_id_produto = ? ORDER BY id_historico",
                    Products::entry, productId));
        }

        @Override
        public void savePriceHistory(int productId, PriceHistory<ProductPriceEntry> history) {
            db.<Void>withConnection(c -> {
                for (ProductPriceEntry e : history.entries()) {
                    if (e.id() == 0) {
                        e.assignId(insert(c, "INSERT INTO HISTORICO_PRODUTO (PRODUTO_id_produto, preco_venda,"
                                + " preco_custo, pontos_gerados, data_inicio, data_fim, ativo)"
                                + " VALUES (?, ?, ?, ?, ?, ?, ?)", productId, e.salePrice(), e.costPrice(),
                                e.points(), e.startDate(), e.endDate(), e.active()));
                    } else {
                        update(c, "UPDATE HISTORICO_PRODUTO SET data_fim = ?, ativo = ? WHERE id_historico = ?",
                                e.endDate(), e.active(), e.id());
                    }
                }
                return null;
            });
        }
    }
}
