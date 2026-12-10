package com.loja.backend;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class Csv {
    private Csv() {}

    // Separador ";" e BOM para o Excel em português abrir acentos e colunas certo
    public static String gerar(List<String> colunas, List<Map<String, Object>> linhas) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(String.join(";", colunas)).append("\r\n");
        for (Map<String, Object> l : linhas) {
            sb.append(colunas.stream().map(c -> {
                Object v = l.get(c);
                String s = v == null ? "" : v.toString();
                if (v instanceof Number) s = s.replace('.', ',');   // decimal no padrão brasileiro
                return "\"" + s.replace("\"", "\"\"") + "\"";
            }).collect(Collectors.joining(";"))).append("\r\n");
        }
        return sb.toString();
    }
}
