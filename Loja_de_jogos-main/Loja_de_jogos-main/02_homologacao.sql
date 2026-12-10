-- Execute conectado ao banco: CREATE DATABASE loja_homologacao;
CREATE EXTENSION IF NOT EXISTS postgres_fdw;
CREATE SERVER srv_producao FOREIGN DATA WRAPPER postgres_fdw
  OPTIONS (host 'localhost', port '5432', dbname 'loja_producao');
CREATE USER MAPPING FOR CURRENT_USER SERVER srv_producao
  OPTIONS (user 'postgres', password 'SUA_SENHA');   -- ajuste usuário/senha
CREATE SCHEMA stg;
IMPORT FOREIGN SCHEMA public FROM SERVER srv_producao INTO stg;

-- Dimensões
CREATE TABLE dim_tempo (
  sk_tempo INT PRIMARY KEY, data DATE UNIQUE NOT NULL, dia INT, mes INT,
  nome_mes TEXT, trimestre INT, ano INT);
INSERT INTO dim_tempo
SELECT to_char(d,'YYYYMMDD')::INT, d, EXTRACT(DAY FROM d), EXTRACT(MONTH FROM d),
       to_char(d,'TMMonth'), EXTRACT(QUARTER FROM d), EXTRACT(YEAR FROM d)
FROM generate_series('2023-01-01'::date,'2027-12-31','1 day') d;

CREATE TABLE dim_cliente (
  sk_cliente SERIAL PRIMARY KEY, id_cliente INT UNIQUE NOT NULL,
  nome VARCHAR(100), cidade VARCHAR(60), estado CHAR(2));
CREATE TABLE dim_jogo (
  sk_jogo SERIAL PRIMARY KEY, id_jogo INT UNIQUE NOT NULL, titulo VARCHAR(120),
  genero VARCHAR(40), plataforma VARCHAR(40), desenvolvedora VARCHAR(80), preco NUMERIC(10,2));
CREATE TABLE dim_pagamento (
  sk_pagamento SERIAL PRIMARY KEY, forma_pagamento VARCHAR(30) UNIQUE NOT NULL);

-- Fato
CREATE TABLE fato_vendas (
  id_venda INT NOT NULL,
  sk_jogo INT NOT NULL REFERENCES dim_jogo,
  sk_cliente INT NOT NULL REFERENCES dim_cliente,
  sk_tempo INT NOT NULL REFERENCES dim_tempo,
  sk_pagamento INT NOT NULL REFERENCES dim_pagamento,
  quantidade INT NOT NULL, valor_total NUMERIC(12,2) NOT NULL,
  PRIMARY KEY (id_venda, sk_jogo));

-- Views de carga (leem da produção via stg)
CREATE VIEW vw_carga_dim_cliente AS
  SELECT id_cliente, nome, cidade, estado FROM stg.cliente;
CREATE VIEW vw_carga_dim_jogo AS
  SELECT j.id_jogo, j.titulo, g.nome AS genero, p.nome AS plataforma,
         d.nome AS desenvolvedora, j.preco
  FROM stg.jogo j
  JOIN stg.genero g ON g.id_genero = j.id_genero
  JOIN stg.plataforma p ON p.id_plataforma = j.id_plataforma
  JOIN stg.desenvolvedora d ON d.id_desenvolvedora = j.id_desenvolvedora;
CREATE VIEW vw_carga_dim_pagamento AS
  SELECT DISTINCT forma_pagamento FROM stg.venda WHERE forma_pagamento IS NOT NULL;
CREATE VIEW vw_carga_fato AS
  SELECT v.id_venda, iv.id_jogo, v.id_cliente, v.data_venda::date AS data,
         v.forma_pagamento, iv.quantidade, iv.quantidade * iv.preco_unitario AS valor_total
  FROM stg.venda v JOIN stg.item_venda iv ON iv.id_venda = v.id_venda;

-- Procedimento de carga (incremental)
CREATE OR REPLACE PROCEDURE carregar_dw() LANGUAGE plpgsql AS $$
BEGIN
  INSERT INTO dim_cliente (id_cliente,nome,cidade,estado)
    SELECT * FROM vw_carga_dim_cliente
    ON CONFLICT (id_cliente) DO UPDATE
      SET nome=EXCLUDED.nome, cidade=EXCLUDED.cidade, estado=EXCLUDED.estado;
  INSERT INTO dim_jogo (id_jogo,titulo,genero,plataforma,desenvolvedora,preco)
    SELECT * FROM vw_carga_dim_jogo
    ON CONFLICT (id_jogo) DO UPDATE
      SET titulo=EXCLUDED.titulo, genero=EXCLUDED.genero, plataforma=EXCLUDED.plataforma,
          desenvolvedora=EXCLUDED.desenvolvedora, preco=EXCLUDED.preco;
  INSERT INTO dim_pagamento (forma_pagamento)
    SELECT * FROM vw_carga_dim_pagamento ON CONFLICT DO NOTHING;
  INSERT INTO fato_vendas
    SELECT f.id_venda, dj.sk_jogo, dc.sk_cliente, dt.sk_tempo, dp.sk_pagamento,
           f.quantidade, f.valor_total
    FROM vw_carga_fato f
    JOIN dim_jogo dj ON dj.id_jogo = f.id_jogo
    JOIN dim_cliente dc ON dc.id_cliente = f.id_cliente
    JOIN dim_tempo dt ON dt.data = f.data
    JOIN dim_pagamento dp ON dp.forma_pagamento = f.forma_pagamento
    ON CONFLICT DO NOTHING;
END; $$;

CALL carregar_dw();

-- Consultas analíticas
-- Faturamento por mês
SELECT t.ano, t.mes, SUM(f.valor_total) AS faturamento
FROM fato_vendas f JOIN dim_tempo t USING (sk_tempo) GROUP BY 1,2 ORDER BY 1,2;
-- Top jogos por gênero
SELECT j.genero, j.titulo, SUM(f.quantidade) AS unidades
FROM fato_vendas f JOIN dim_jogo j USING (sk_jogo) GROUP BY 1,2 ORDER BY 1,3 DESC;
-- Vendas por estado
SELECT c.estado, SUM(f.valor_total) AS total
FROM fato_vendas f JOIN dim_cliente c USING (sk_cliente) GROUP BY 1 ORDER BY 2 DESC;

SELECT COUNT(*) FROM fato_vendas;
