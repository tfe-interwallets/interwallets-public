package com.interwallets.consent.infrastructure;

import com.interwallets.common.security.ReferenceKey;
import java.sql.SQLException;
import java.util.UUID;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

/** Transactional upgrade. The application key never enters SQL or Flyway placeholders. */
@Component
public class V4__protect_references extends BaseJavaMigration {
    private final ReferenceKey key;
    private final ProtectedReferences references;

    public V4__protect_references(ReferenceKey key, ProtectedReferences references) {
        this.key = key;
        this.references = references;
    }

    @Override
    public void migrate(Context context) throws SQLException {
        var db = context.getConnection();
        try (var ddl = db.createStatement()) {
            ddl.execute("CREATE TABLE reference_key_check (marker bytea NOT NULL)");
            try (var insert = db.prepareStatement("INSERT INTO reference_key_check VALUES (?)")) {
                insert.setBytes(1, key.derive("consent/check/v1"));
                insert.executeUpdate();
            }
            ddl.execute("ALTER TABLE linked_account ADD reference_ciphertext bytea, ADD reference_index varchar(64)");
            try (var read = db.prepareStatement("SELECT id, link_id, external_account_id FROM linked_account");
                    var write = db.prepareStatement(
                            "UPDATE linked_account SET reference_ciphertext=?, reference_index=? WHERE id=?")) {
                read.setFetchSize(256);
                try (var rows = read.executeQuery()) {
                    while (rows.next()) {
                        UUID id = rows.getObject(1, UUID.class);
                        UUID link = rows.getObject(2, UUID.class);
                        String value = rows.getString(3);
                        write.setBytes(1, references.seal(id, link, value));
                        write.setString(2, references.index(link, value));
                        write.setObject(3, id);
                        write.executeUpdate();
                    }
                }
            }
            ddl.execute("""
                    ALTER TABLE linked_account DROP COLUMN external_account_id,
                        ALTER COLUMN reference_ciphertext SET NOT NULL,
                        ALTER COLUMN reference_index SET NOT NULL,
                        ADD UNIQUE (link_id, reference_index),
                        ADD CHECK (octet_length(reference_ciphertext) >= 28)
                    """);
        }
    }
}
