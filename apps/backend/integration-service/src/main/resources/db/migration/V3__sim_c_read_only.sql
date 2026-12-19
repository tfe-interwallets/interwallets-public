UPDATE provider_capability
SET supported = false
WHERE provider_code = 'sim-c' AND resource = 'transfers' AND operation IN ('debit', 'credit');
