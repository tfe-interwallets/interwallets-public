ALTER TABLE transfer_order ADD COLUMN next_action varchar(16)
    CHECK (next_action IN ('RENEW', 'RECONFIRM'));
ALTER TABLE transfer_intent ADD COLUMN resume_order uuid;
CREATE UNIQUE INDEX transfer_resume_key ON transfer_intent(subject, client_key) WHERE resume_order IS NOT NULL;
