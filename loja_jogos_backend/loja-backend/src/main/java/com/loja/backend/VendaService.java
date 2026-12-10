package com.loja.backend;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import javax.sql.DataSource;
import java.util.List;

@Service
public class VendaService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public record Item(int idJogo, int quantidade) {}
    public record VendaRequest(int idCliente, String formaPagamento, List<Item> itens) {}

    public VendaService(Bancos bancos, @Qualifier("producaoDataSource") DataSource ds) {
        this.jdbc = bancos.producao().jdbc();
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    }

    public Integer registrar(VendaRequest req) {
        if (req.itens() == null || req.itens().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A venda precisa de ao menos um item");

        // Se qualquer item falhar (ex.: estoque insuficiente na trigger), tudo é desfeito
        return tx.execute(status -> {
            Integer idVenda = jdbc.queryForObject(
                    "INSERT INTO venda (id_cliente, forma_pagamento) VALUES (?, ?) RETURNING id_venda",
                    Integer.class, req.idCliente(), req.formaPagamento());

            for (Item it : req.itens()) {
                int n = jdbc.update(
                        "INSERT INTO item_venda (id_venda, id_jogo, quantidade, preco_unitario) "
                      + "SELECT ?, id_jogo, ?, preco FROM jogo WHERE id_jogo = ?",
                        idVenda, it.quantidade(), it.idJogo());
                if (n == 0)
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Jogo não encontrado: " + it.idJogo());
            }
            return idVenda;
        });
    }
}
