package com.loja.backend;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

public class SchemaService {
    private final DataSource ds;
    private volatile Map<String, List<String>> cache;

    public SchemaService(DataSource ds) { this.ds = ds; }

    // Tabelas e colunas do schema public (guardadas em cache; reinicie se mudar o banco)
    public Map<String, List<String>> tabelas() {
        if (cache == null) cache = carregar();
        return cache;
    }

    private Map<String, List<String>> carregar() {
        Map<String, List<String>> mapa = new LinkedHashMap<>();
        try (Connection c = ds.getConnection()) {
            DatabaseMetaData md = c.getMetaData();
            try (ResultSet rs = md.getTables(null, "public", "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    String t = rs.getString("TABLE_NAME");
                    List<String> cols = new ArrayList<>();
                    try (ResultSet rc = md.getColumns(null, "public", t, "%")) {
                        while (rc.next()) cols.add(rc.getString("COLUMN_NAME"));
                    }
                    mapa.put(t, cols);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return mapa;
    }

    // Suporta chave composta (ex.: item_venda = id_venda, id_jogo), na ordem da chave
    public List<String> chavesPrimarias(String tabela) {
        TreeMap<Short, String> pks = new TreeMap<>();
        try (Connection c = ds.getConnection();
             ResultSet rs = c.getMetaData().getPrimaryKeys(null, "public", tabela)) {
            while (rs.next()) pks.put(rs.getShort("KEY_SEQ"), rs.getString("COLUMN_NAME"));
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        if (pks.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tabela sem chave primária: " + tabela);
        return new ArrayList<>(pks.values());
    }
}
