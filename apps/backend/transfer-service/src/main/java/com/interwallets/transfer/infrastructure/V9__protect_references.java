package com.interwallets.transfer.infrastructure;

import com.interwallets.common.security.ReferenceKey;
import java.sql.SQLException;
import java.util.UUID;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

/** Transactional upgrade. The application key never enters SQL or Flyway placeholders. */
@Component
public class V9__protect_references extends BaseJavaMigration {
    private final ReferenceKey key;

    public V9__protect_references(ReferenceKey key) {
        this.key = key;
    }

    @Override
    public void migrate(Context context) throws SQLException {
        var db = context.getConnection();
        try (var ddl = db.createStatement()) {
            ddl.execute("CREATE TABLE reference_key_check (marker bytea NOT NULL)");
            try (var insert = db.prepareStatement("INSERT INTO reference_key_check VALUES (?)")) {
                insert.setBytes(1, key.derive("transfer/check/v1"));
                insert.executeUpdate();
            }
            ddl.execute("ALTER TABLE transfer_intent ADD source_mac text, ADD destination_mac text");
            try (var read = db.prepareStatement(
                    "SELECT id, source_ref, destination_ref FROM transfer_intent WHERE consumed_by IS NULL");
                    var write = db.prepareStatement(
                            "UPDATE transfer_intent SET source_mac=?, destination_mac=? WHERE id=?")) {
                read.setFetchSize(256);
                try (var rows = read.executeQuery()) {
                    while (rows.next()) {
                        UUID id = rows.getObject(1, UUID.class);
                        write.setString(1, key.fingerprint("transfer/" + id + "/source", rows.getString(2)));
                        write.setString(2, key.fingerprint("transfer/" + id + "/destination", rows.getString(3)));
                        write.setObject(3, id);
                        write.executeUpdate();
                    }
                }
            }
            ddl.execute("""
                    ALTER TABLE transfer_intent DROP COLUMN source_ref, DROP COLUMN destination_ref,
                        ADD CHECK ((consumed_by IS NOT NULL AND source_mac IS NULL AND destination_mac IS NULL)
                            OR (consumed_by IS NULL AND source_mac IS NOT NULL AND destination_mac IS NOT NULL
                                AND length(source_mac)=64 AND length(destination_mac)=64))
                    """);
            ddl.execute("CREATE INDEX pending_intent_expiry ON transfer_intent(expires_at) WHERE consumed_by IS NULL");
        }
    }
}
