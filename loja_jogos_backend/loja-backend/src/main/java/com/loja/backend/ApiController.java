package com.loja.backend;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*") // libera o front-end; restrinja se for publicar
public class ApiController {
    private final Bancos bancos;
    private final VendaService vendas;
    private final DwService dw;

    public ApiController(Bancos bancos, VendaService vendas, DwService dw) {
        this.bancos = bancos;
        this.vendas = vendas;
        this.dw = dw;
    }

    @GetMapping("/tabelas")
    public Map<String, List<String>> tabelas(@RequestParam(defaultValue = "producao") String banco) {
        return bancos.get(banco).schema().tabelas();
    }

    // ===== CRUD (banco de produção) =====
    @GetMapping("/crud/{tabela}")
    public List<Map<String, Object>> listar(@PathVariable String tabela,
                                            @RequestParam(defaultValue = "100") int limite) {
        return bancos.producao().listar(tabela, limite);
    }

    @PostMapping("/crud/{tabela}")
    public ResponseEntity<Void> criar(@PathVariable String tabela, @RequestBody Map<String, Object> dados) {
        bancos.producao().criar(tabela, dados);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PutMapping("/crud/{tabela}/{id}")
    public ResponseEntity<Void> atualizar(@PathVariable String tabela, @PathVariable String id,
                                          @RequestBody Map<String, Object> dados) {
        return bancos.producao().atualizar(tabela, id, dados) > 0
                ? ResponseEntity.ok().build() : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/crud/{tabela}/{id}")
    public ResponseEntity<Void> remover(@PathVariable String tabela, @PathVariable String id) {
        return bancos.producao().remover(tabela, id) > 0
                ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    // ===== Venda completa (venda + itens, com baixa de estoque pela trigger) =====
    @PostMapping("/vendas")
    public ResponseEntity<Map<String, Object>> registrarVenda(@RequestBody VendaService.VendaRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id_venda", vendas.registrar(req)));
    }

    // ===== Relatório personalizado (qualquer tabela de produção ou do DW) =====
    public record RelatorioRequest(String banco, String tabela, List<String> colunas) {}

    @PostMapping("/relatorio")
    public List<Map<String, Object>> relatorio(@RequestBody RelatorioRequest r) {
        return bancos.get(r.banco() == null ? "producao" : r.banco()).relatorio(r.tabela(), r.colunas());
    }

    @GetMapping("/relatorio/csv")
    public ResponseEntity<byte[]> relatorioCsv(@RequestParam(defaultValue = "producao") String banco,
                                               @RequestParam String tabela,
                                               @RequestParam List<String> colunas) {
        return csv(tabela, Csv.gerar(colunas, bancos.get(banco).relatorio(tabela, colunas)));
    }

    // ===== Área de dados (DW) =====
    @PostMapping("/dw/carregar")
    public Map<String, String> carregar() {
        dw.carregar();
        return Map.of("status", "Carga do DW concluída");
    }

    @PostMapping("/dw/analise")
    public List<Map<String, Object>> analise(@RequestBody DwService.Consulta c) {
        return dw.executar(c).linhas();
    }

    @GetMapping("/dw/analise/csv")
    public ResponseEntity<byte[]> analiseCsv(@RequestParam(required = false) List<String> dimensoes,
                                             @RequestParam List<String> metricas) {
        DwService.Resultado r = dw.executar(new DwService.Consulta(dimensoes, metricas));
        return csv("analise_vendas", Csv.gerar(r.colunas(), r.linhas()));
    }

    private ResponseEntity<byte[]> csv(String nome, String conteudo) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + nome + ".csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(conteudo.getBytes(StandardCharsets.UTF_8));
    }
}
