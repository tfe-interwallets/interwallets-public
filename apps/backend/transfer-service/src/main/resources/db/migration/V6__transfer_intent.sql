CREATE TABLE transfer_intent (
    id uuid PRIMARY KEY,
    subject varchar(255) NOT NULL,
    client_key uuid NOT NULL,
    request_hash varchar(64) NOT NULL CHECK (char_length(request_hash) = 64),
    source_provider text NOT NULL,
    source_ref text NOT NULL,
    destination_provider text NOT NULL,
    destination_ref text NOT NULL,
    currency varchar(3) NOT NULL,
    cents bigint NOT NULL CHECK (cents > 0),
    expires_at timestamptz NOT NULL,
    consumed_by uuid
);
CREATE INDEX transfer_intent_order ON transfer_intent(consumed_by);
