package com.loja.backend;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import javax.sql.DataSource;

@Component
public class Bancos {
    private final CrudService producao;
    private final CrudService dw;

    public Bancos(@Qualifier("producaoDataSource") DataSource p,
                  @Qualifier("dwDataSource") DataSource d) {
        this.producao = new CrudService(new JdbcTemplate(p), new SchemaService(p));
        this.dw = new CrudService(new JdbcTemplate(d), new SchemaService(d));
    }

    public CrudService producao() { return producao; }
    public CrudService dw() { return dw; }

    public CrudService get(String nome) {
        return switch (nome) {
            case "producao" -> producao;
            case "dw" -> dw;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use banco=producao ou banco=dw");
        };
    }
}
