package com.loja.backend;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class DwService {
    private static final Set<String> METRICAS = Set.of("quantidade", "valor_total");
    private final CrudService dw;

    public record Consulta(List<String> dimensoes, List<String> metricas) {}
    public record Resultado(List<String> colunas, List<Map<String, Object>> linhas) {}

    public DwService(Bancos bancos) { this.dw = bancos.dw(); }

    // Roda o ETL: producao -> stg (postgres_fdw) -> dimensões e fato
    public void carregar() {
        dw.jdbc().execute("CALL carregar_dw()");
    }

    private static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }

    // Ex.: dimensoes = ["dim_jogo.genero", "dim_tempo.ano"], metricas = ["valor_total"]
    public Resultado executar(Consulta c) {
        List<String> dims = c.dimensoes() == null ? List.of() : c.dimensoes().stream().distinct().toList();
        List<String> mets = c.metricas() == null ? List.of() : c.metricas().stream().distinct().toList();
        if (mets.isEmpty()) throw bad("Escolha ao menos uma métrica: " + METRICAS);

        Map<String, List<String>> tabelas = dw.schema().tabelas();
        List<String> select = new ArrayList<>();
        List<String> colunas = new ArrayList<>();
        Set<String> joins = new LinkedHashSet<>();

        for (String d : dims) {
            String[] p = d.split("\\.");
            if (p.length != 2 || !p[0].startsWith("dim_")
                    || !tabelas.containsKey(p[0]) || !tabelas.get(p[0]).contains(p[1]))
                throw bad("Dimensão inválida: " + d);
            String nome = p[0].substring(4);          // dim_jogo -> jogo
            String alias = nome + "_" + p[1];         // jogo_genero
            String sk = "sk_" + nome;                 // chave substituta: sk_jogo
            select.add(CrudService.q(p[0]) + "." + CrudService.q(p[1]) + " AS " + alias);
            colunas.add(alias);
            joins.add("JOIN " + CrudService.q(p[0]) + " ON " + CrudService.q(p[0]) + "." + sk + " = f." + sk);
        }
        for (String m : mets) {
            if (!METRICAS.contains(m)) throw bad("Métrica inválida: " + m);
            select.add("SUM(f." + m + ") AS total_" + m);
            colunas.add("total_" + m);
        }

        String sql = "SELECT " + String.join(", ", select)
                + " FROM fato_vendas f " + String.join(" ", joins);
        if (!dims.isEmpty()) {
            String pos = IntStream.rangeClosed(1, dims.size()).mapToObj(String::valueOf)
                    .collect(Collectors.joining(", "));
            sql += " GROUP BY " + pos + " ORDER BY " + pos;
        }
        return new Resultado(colunas, dw.jdbc().queryForList(sql));
    }
}
