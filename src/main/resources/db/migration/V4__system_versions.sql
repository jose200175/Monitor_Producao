CREATE TABLE versoes_sistema (
    id BIGSERIAL PRIMARY KEY,
    descricao VARCHAR(200) NOT NULL,
    criado_em TIMESTAMP NOT NULL,
    snapshot_json TEXT NOT NULL
);
