ALTER TABLE transfer_order ADD COLUMN credit_reconfirmation_required boolean NOT NULL DEFAULT false;

UPDATE transfer_order SET credit_reconfirmation_required = true
WHERE pending_leg = 'DEBIT' AND next_action = 'RENEW';
