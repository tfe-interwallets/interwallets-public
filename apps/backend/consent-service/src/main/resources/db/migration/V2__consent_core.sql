-- Núcleo de vinculaciones y consentimientos (RF-03..RF-07, RF-48, RF-49, T-18).
-- V1 no se edita: esta migración adapta su esquema.

-- 1) Identidad: el claim "sub" de Keycloak se guarda como texto, sin asumir que sea un UUID.
DROP INDEX idx_provider_link_user_id;
ALTER TABLE provider_link RENAME COLUMN user_id TO user_sub;
ALTER TABLE provider_link ALTER COLUMN user_sub TYPE varchar(255) USING user_sub::text;
CREATE INDEX idx_provider_link_user_sub ON provider_link (user_sub);

-- 2) Estados: ACTIVE pasa a llamarse LINKED.
ALTER TABLE provider_link DROP CONSTRAINT ck_provider_link_status;
UPDATE provider_link SET status = 'LINKED' WHERE status = 'ACTIVE';
ALTER TABLE provider_link
    ADD CONSTRAINT ck_provider_link_status CHECK (status IN ('LINKED', 'REVOKED', 'EXPIRED'));

-- 3) revoked_at se informa si y solo si el vínculo está revocado.
UPDATE provider_link SET revoked_at = linked_at WHERE status = 'REVOKED' AND revoked_at IS NULL;
UPDATE provider_link SET revoked_at = NULL WHERE status <> 'REVOKED';
ALTER TABLE provider_link
    ADD CONSTRAINT ck_provider_link_revoked_at CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL));

-- 4) Auditoría de cambios y bloqueo optimista (@Version).
ALTER TABLE provider_link ADD COLUMN updated_at timestamptz NOT NULL DEFAULT now();
ALTER TABLE provider_link ADD COLUMN version bigint NOT NULL DEFAULT 0;

-- 5) Como máximo un vínculo vigente (no revocado) por usuario y proveedor.
--    Revincular después de revocar crea una fila nueva; la revocada queda como historial.
CREATE UNIQUE INDEX uk_provider_link_user_provider_current
    ON provider_link (user_sub, provider_code)
    WHERE status <> 'REVOKED';

-- 6) El consentimiento actual de un vínculo es el más reciente.
CREATE INDEX idx_consent_link_granted ON consent (link_id, granted_at DESC);
