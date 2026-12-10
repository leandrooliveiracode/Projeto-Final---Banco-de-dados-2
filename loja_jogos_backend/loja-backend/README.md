# Loja de Jogos - Backend (Spring Boot + PostgreSQL)

## Requisitos
- Java 17+
- Maven (ou use o Maven embutido da IDE)
- PostgreSQL com os bancos `loja_producao` e o de homologação (DW) já criados

## Como rodar
1. Abra a pasta `loja-backend` na IDE (IntelliJ: File > Open > selecione o pom.xml;
   Eclipse: Import > Existing Maven Projects; VS Code: abra a pasta com o Extension Pack for Java).
2. Edite `src/main/resources/application.properties` com usuário, senha e nome dos bancos.
3. Rode a classe `BackendApplication` (ou `mvn spring-boot:run`).
4. Teste em `http://localhost:8080/api/tabelas`.

## Endpoints
| Método | Rota | O que faz |
|---|---|---|
| GET | /api/tabelas?banco=producao\|dw | Lista tabelas e colunas |
| GET | /api/crud/{tabela}?limite=100 | Lista registros |
| POST | /api/crud/{tabela} | Cria registro (JSON com as colunas) |
| PUT | /api/crud/{tabela}/{id} | Atualiza (chave composta: 1,3) |
| DELETE | /api/crud/{tabela}/{id} | Remove (chave composta: 1,3) |
| POST | /api/vendas | Venda + itens em transação (trigger de estoque) |
| POST | /api/relatorio | Relatório personalizado (banco, tabela, colunas) |
| GET | /api/relatorio/csv?banco=&tabela=&colunas=a,b | Exporta CSV |
| POST | /api/dw/carregar | Executa CALL carregar_dw() |
| POST | /api/dw/analise | Análise dimensional (dimensoes + metricas) |
| GET | /api/dw/analise/csv?dimensoes=&metricas= | Exporta análise em CSV |

## Exemplos de JSON
Venda:
{"idCliente":1,"formaPagamento":"Pix","itens":[{"idJogo":1,"quantidade":2}]}

Análise:
{"dimensoes":["dim_tempo.ano","dim_jogo.genero"],"metricas":["valor_total","quantidade"]}

Relatório:
{"banco":"producao","tabela":"jogo","colunas":["titulo","preco","estoque"]}
