-- Execute conectado ao banco: CREATE DATABASE loja_producao;
CREATE TABLE cliente (
  id_cliente SERIAL PRIMARY KEY, nome VARCHAR(100) NOT NULL,
  email VARCHAR(120) UNIQUE NOT NULL, cidade VARCHAR(60), estado CHAR(2),
  data_cadastro DATE DEFAULT CURRENT_DATE);
CREATE TABLE plataforma (id_plataforma SERIAL PRIMARY KEY, nome VARCHAR(40) NOT NULL);
CREATE TABLE genero (id_genero SERIAL PRIMARY KEY, nome VARCHAR(40) NOT NULL);
CREATE TABLE desenvolvedora (id_desenvolvedora SERIAL PRIMARY KEY, nome VARCHAR(80) NOT NULL);
CREATE TABLE jogo (
  id_jogo SERIAL PRIMARY KEY, titulo VARCHAR(120) NOT NULL,
  preco NUMERIC(10,2) NOT NULL CHECK (preco >= 0), data_lancamento DATE,
  id_genero INT REFERENCES genero, id_plataforma INT REFERENCES plataforma,
  id_desenvolvedora INT REFERENCES desenvolvedora, estoque INT DEFAULT 0);
CREATE TABLE venda (
  id_venda SERIAL PRIMARY KEY, id_cliente INT REFERENCES cliente,
  data_venda TIMESTAMP DEFAULT NOW(), forma_pagamento VARCHAR(30));
CREATE TABLE item_venda (
  id_venda INT REFERENCES venda, id_jogo INT REFERENCES jogo,
  quantidade INT NOT NULL CHECK (quantidade > 0),
  preco_unitario NUMERIC(10,2) NOT NULL, PRIMARY KEY (id_venda, id_jogo));

-- Trigger: baixa de estoque a cada item vendido
CREATE FUNCTION fn_baixa_estoque() RETURNS trigger AS $$
BEGIN
  UPDATE jogo SET estoque = estoque - NEW.quantidade WHERE id_jogo = NEW.id_jogo;
  IF (SELECT estoque FROM jogo WHERE id_jogo = NEW.id_jogo) < 0 THEN
    RAISE EXCEPTION 'Estoque insuficiente para o jogo %', NEW.id_jogo;
  END IF;
  RETURN NEW;
END; $$ LANGUAGE plpgsql;
CREATE TRIGGER trg_baixa_estoque AFTER INSERT ON item_venda
FOR EACH ROW EXECUTE FUNCTION fn_baixa_estoque();

-- Dados de exemplo
INSERT INTO genero (nome) VALUES ('RPG'),('Aventura'),('Esporte');
INSERT INTO plataforma (nome) VALUES ('PC'),('PS5'),('Switch');
INSERT INTO desenvolvedora (nome) VALUES ('Estúdio Alfa'),('Estúdio Beta');
INSERT INTO cliente (nome,email,cidade,estado) VALUES
 ('Ana Lima','ana@email.com','João Pessoa','PB'),
 ('Bruno Reis','bruno@email.com','Recife','PE');
INSERT INTO jogo (titulo,preco,data_lancamento,id_genero,id_plataforma,id_desenvolvedora,estoque) VALUES
 ('Reino Perdido',199.90,'2024-05-10',1,1,1,50),
 ('Corrida Total',149.90,'2025-03-01',3,2,2,30),
 ('Ilha Misteriosa',99.90,'2023-11-20',2,3,1,40);
INSERT INTO venda (id_cliente,data_venda,forma_pagamento) VALUES
 (1,'2025-06-15 10:00','Cartão'),(2,'2025-07-02 15:30','Pix');
INSERT INTO item_venda VALUES (1,1,1,199.90),(1,3,2,99.90),(2,2,1,149.90);
