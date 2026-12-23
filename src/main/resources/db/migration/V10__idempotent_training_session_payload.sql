-- V10 - Store the canonical client payload hash to make offline retries safe.
ALTER TABLE sessoes_treino
    ADD COLUMN payload_hash CHAR(64) NULL AFTER atualizado_em;
