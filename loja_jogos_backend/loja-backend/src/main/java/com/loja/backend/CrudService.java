package com.loja.backend;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.web.server.ResponseStatusException;
import java.sql.Types;
import java.util.*;
import java.util.stream.Collectors;

public class CrudService {
    private final JdbcTemplate jdbc;
    private final SchemaService schema;

    public CrudService(JdbcTemplate jdbc, SchemaService schema) {
        this.jdbc = jdbc;
        this.schema = schema;
    }

    public JdbcTemplate jdbc() { return jdbc; }
    public SchemaService schema() { return schema; }

    public static String q(String nome) { return "\"" + nome + "\""; }

    private static ResponseStatusException erro(HttpStatus s, String msg) {
        return new ResponseStatusException(s, msg);
    }

    // Types.OTHER deixa o Postgres converter o texto para o tipo da coluna (data, número...)
    private static Object param(Object v) {
        return v instanceof String ? new SqlParameterValue(Types.OTHER, v) : v;
    }

    // Só aceita tabelas e colunas que existem de verdade (evita SQL injection)
    private List<String> colunasDe(String tabela) {
        List<String> cols = schema.tabelas().get(tabela);
        if (cols == null) throw erro(HttpStatus.NOT_FOUND, "Tabela não encontrada: " + tabela);
        return cols;
    }

    private List<String> validar(String tabela, Collection<String> pedidas) {
        List<String> validas = colunasDe(tabela);
        if (pedidas == null || pedidas.isEmpty())
            throw erro(HttpStatus.BAD_REQUEST, "Informe ao menos uma coluna");
        for (String c : pedidas)
            if (!validas.contains(c)) throw erro(HttpStatus.BAD_REQUEST, "Coluna inválida: " + c);
        return new ArrayList<>(pedidas);
    }

    private String where(List<String> pks) {
        return pks.stream().map(pk -> q(pk) + " = ?").collect(Collectors.joining(" AND "));
    }

    // id "1" para chave simples, "1,3" para chave composta
    private List<Object> chave(List<String> pks, String id) {
        String[] partes = id.split(",");
        if (partes.length != pks.size())
            throw erro(HttpStatus.BAD_REQUEST, "Chave primária esperada: " + String.join(",", pks));
        return Arrays.stream(partes).map(p -> param(p.trim())).toList();
    }

    public List<Map<String, Object>> listar(String tabela, int limite) {
        colunasDe(tabela);
        int lim = Math.min(Math.max(limite, 1), 1000);
        return jdbc.queryForList("SELECT * FROM " + q(tabela) + " ORDER BY 1 LIMIT ?", lim);
    }

    public void criar(String tabela, Map<String, Object> dados) {
        List<String> cols = validar(tabela, dados.keySet());
        String sql = "INSERT INTO " + q(tabela) + " ("
                + cols.stream().map(CrudService::q).collect(Collectors.joining(", "))
                + ") VALUES (" + cols.stream().map(c -> "?").collect(Collectors.joining(", ")) + ")";
        jdbc.update(sql, cols.stream().map(c -> param(dados.get(c))).toArray());
    }

    public int atualizar(String tabela, String id, Map<String, Object> dados) {
        List<String> cols = validar(tabela, dados.keySet());
        List<String> pks = schema.chavesPrimarias(tabela);
        List<Object> args = new ArrayList<>(cols.stream().map(c -> param(dados.get(c))).toList());
        args.addAll(chave(pks, id));
        String sql = "UPDATE " + q(tabela) + " SET "
                + cols.stream().map(c -> q(c) + " = ?").collect(Collectors.joining(", "))
                + " WHERE " + where(pks);
        return jdbc.update(sql, args.toArray());
    }

    public int remover(String tabela, String id) {
        colunasDe(tabela);
        List<String> pks = schema.chavesPrimarias(tabela);
        return jdbc.update("DELETE FROM " + q(tabela) + " WHERE " + where(pks),
                chave(pks, id).toArray());
    }

    // Relatório personalizado: o usuário escolhe tabela e colunas
    public List<Map<String, Object>> relatorio(String tabela, List<String> colunas) {
        List<String> cols = validar(tabela, colunas);
        return jdbc.queryForList("SELECT "
                + cols.stream().map(CrudService::q).collect(Collectors.joining(", "))
                + " FROM " + q(tabela));
    }
}
